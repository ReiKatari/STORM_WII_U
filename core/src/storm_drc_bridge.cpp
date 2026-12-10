#include "storm_drc_bridge.hpp"

#include <algorithm>
#include <atomic>
#include <cstring>

#ifdef _WIN32
#ifndef WIN32_LEAN_AND_MEAN
#define WIN32_LEAN_AND_MEAN
#endif
#ifndef NOMINMAX
#define NOMINMAX
#endif
#include <winsock2.h>
#include <ws2tcpip.h>
#ifdef _MSC_VER
#pragma comment(lib, "ws2_32.lib")
#endif
#else
#include <arpa/inet.h>
#include <errno.h>
#include <fcntl.h>
#include <netinet/in.h>
#include <netinet/tcp.h>
#include <poll.h>
#include <sys/socket.h>
#include <sys/types.h>
#include <unistd.h>
#endif

namespace storm::drc {

namespace {

constexpr uint32_t kTileSize = 32u;
constexpr size_t kHeaderBytes = 20u;
constexpr size_t kFramePixelCount = static_cast<size_t>(kDrcWidth) * kDrcHeight;

#ifdef _WIN32
using NativeSock = SOCKET;
constexpr NativeSock kNativeInvalid = INVALID_SOCKET;
using SockLen = int;

void ensureNetworkInit() {
    static struct WsaInit {
        WsaInit() {
            WSADATA wsa{};
            WSAStartup(MAKEWORD(2, 2), &wsa);
        }
        ~WsaInit() {
            WSACleanup();
        }
    } instance;
    (void)instance;
}

NativeSock toNative(intptr_t h) {
    return (h < 0) ? INVALID_SOCKET : static_cast<SOCKET>(h);
}

intptr_t fromNative(NativeSock s) {
    return (s == INVALID_SOCKET) ? -1 : static_cast<intptr_t>(s);
}

void closeNativeSocket(intptr_t& h) {
    if (h >= 0) {
        closesocket(toNative(h));
        h = -1;
    }
}

bool setNonBlocking(intptr_t h) {
    u_long mode = 1;
    return ioctlsocket(toNative(h), FIONBIO, &mode) == 0;
}

bool lastErrorWouldBlock() {
    const int err = WSAGetLastError();
    return err == WSAEWOULDBLOCK || err == WSAEINPROGRESS;
}
#else
using NativeSock = int;
constexpr NativeSock kNativeInvalid = -1;
using SockLen = socklen_t;

void ensureNetworkInit() {}

NativeSock toNative(intptr_t h) {
    return static_cast<int>(h);
}

intptr_t fromNative(NativeSock s) {
    return (s < 0) ? -1 : static_cast<intptr_t>(s);
}

void closeNativeSocket(intptr_t& h) {
    if (h >= 0) {
        ::close(toNative(h));
        h = -1;
    }
}

bool setNonBlocking(intptr_t h) {
    const int flags = fcntl(toNative(h), F_GETFL, 0);
    if (flags < 0) return false;
    return fcntl(toNative(h), F_SETFL, flags | O_NONBLOCK) == 0;
}

bool lastErrorWouldBlock() {
    return errno == EAGAIN || errno == EWOULDBLOCK || errno == EINPROGRESS;
}
#endif

void setTcpNoDelay(intptr_t h) {
    int one = 1;
    setsockopt(toNative(h), IPPROTO_TCP, TCP_NODELAY, reinterpret_cast<const char*>(&one), sizeof(one));
}

bool waitSocketReadable(intptr_t h, uint32_t timeoutMs) {
    if (h < 0) return false;
    fd_set rfds;
    FD_ZERO(&rfds);
    FD_SET(toNative(h), &rfds);
    timeval tv{};
    tv.tv_sec = static_cast<long>(timeoutMs / 1000u);
    tv.tv_usec = static_cast<long>((timeoutMs % 1000u) * 1000u);
#ifdef _WIN32
    const int rc = select(0, &rfds, nullptr, nullptr, &tv);
#else
    const int rc = select(toNative(h) + 1, &rfds, nullptr, nullptr, &tv);
#endif
    return rc > 0;
}

bool waitSocketWritable(intptr_t h, uint32_t timeoutMs) {
    if (h < 0) return false;
    fd_set wfds;
    FD_ZERO(&wfds);
    FD_SET(toNative(h), &wfds);
    timeval tv{};
    tv.tv_sec = static_cast<long>(timeoutMs / 1000u);
    tv.tv_usec = static_cast<long>((timeoutMs % 1000u) * 1000u);
#ifdef _WIN32
    const int rc = select(0, nullptr, &wfds, nullptr, &tv);
#else
    const int rc = select(toNative(h) + 1, nullptr, &wfds, nullptr, &tv);
#endif
    return rc > 0;
}

bool sendAllSocket(intptr_t h, const uint8_t* data, size_t size) {
    if (h < 0) return false;
    size_t sent = 0;
    while (sent < size) {
        const int chunk = static_cast<int>(std::min<size_t>(size - sent, 65536u));
        const int n = ::send(toNative(h), reinterpret_cast<const char*>(data + sent), chunk, 0);
        if (n > 0) {
            sent += static_cast<size_t>(n);
        } else if (n < 0 && lastErrorWouldBlock()) {
            if (!waitSocketWritable(h, 500u)) {
                return false;
            }
        } else {
            return false;
        }
    }
    return true;
}

void writeLe16(std::vector<uint8_t>& buf, uint16_t v) {
    buf.push_back(static_cast<uint8_t>(v & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 8) & 0xFFu));
}

void writeLe32(std::vector<uint8_t>& buf, uint32_t v) {
    buf.push_back(static_cast<uint8_t>(v & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 8) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 16) & 0xFFu));
    buf.push_back(static_cast<uint8_t>((v >> 24) & 0xFFu));
}

void writeLe64(std::vector<uint8_t>& buf, uint64_t v) {
    writeLe32(buf, static_cast<uint32_t>(v & 0xFFFFFFFFu));
    writeLe32(buf, static_cast<uint32_t>((v >> 32) & 0xFFFFFFFFu));
}

void writeFloatLe(std::vector<uint8_t>& buf, float f) {
    uint32_t bits = 0;
    std::memcpy(&bits, &f, sizeof(bits));
    writeLe32(buf, bits);
}

uint16_t readLe16(const uint8_t* p) {
    return static_cast<uint16_t>(p[0]) | (static_cast<uint16_t>(p[1]) << 8);
}

uint32_t readLe32(const uint8_t* p) {
    return static_cast<uint32_t>(p[0]) |
           (static_cast<uint32_t>(p[1]) << 8) |
           (static_cast<uint32_t>(p[2]) << 16) |
           (static_cast<uint32_t>(p[3]) << 24);
}

uint64_t readLe64(const uint8_t* p) {
    return static_cast<uint64_t>(readLe32(p)) |
           (static_cast<uint64_t>(readLe32(p + 4)) << 32);
}

float readFloatLe(const uint8_t* p) {
    const uint32_t bits = readLe32(p);
    float f = 0.0f;
    std::memcpy(&f, &bits, sizeof(f));
    return f;
}

bool tileChanged(const uint32_t* curr, const uint32_t* prev, uint32_t tx, uint32_t ty, uint32_t tw, uint32_t th) {
    if (!prev) return true;
    for (uint32_t y = 0; y < th; ++y) {
        const size_t rowStart = static_cast<size_t>(ty + y) * kDrcWidth + tx;
        if (std::memcmp(curr + rowStart, prev + rowStart, tw * sizeof(uint32_t)) != 0) {
            return true;
        }
    }
    return false;
}

void compressTileRlePixels(const uint32_t* curr, uint32_t tx, uint32_t ty, uint32_t tw, uint32_t th, std::vector<uint8_t>& out) {
    std::vector<uint32_t> linear;
    linear.reserve(static_cast<size_t>(tw) * th);
    for (uint32_t y = 0; y < th; ++y) {
        const uint32_t* row = curr + static_cast<size_t>(ty + y) * kDrcWidth + tx;
        linear.insert(linear.end(), row, row + tw);
    }

    size_t i = 0;
    const size_t n = linear.size();
    while (i < n) {
        // Count identical pixel run
        size_t run = 1;
        while (i + run < n && run < 128u && linear[i + run] == linear[i]) {
            ++run;
        }
        if (run >= 2u) {
            out.push_back(static_cast<uint8_t>(0x80u | (run - 1u)));
            writeLe32(out, linear[i]);
            i += run;
        } else {
            size_t litStart = i;
            size_t litCount = 1;
            while (litStart + litCount < n && litCount < 128u) {
                if (litStart + litCount + 1 < n && linear[litStart + litCount] == linear[litStart + litCount + 1]) {
                    break;
                }
                ++litCount;
            }
            out.push_back(static_cast<uint8_t>(litCount - 1u));
            for (size_t k = 0; k < litCount; ++k) {
                writeLe32(out, linear[litStart + k]);
            }
            i += litCount;
        }
    }
}

bool decompressTileRlePixels(const uint8_t* src, size_t srcSize, uint32_t tx, uint32_t ty, uint32_t tw, uint32_t th, uint32_t* dstFrame) {
    const size_t expectedPixels = static_cast<size_t>(tw) * th;
    std::vector<uint32_t> linear;
    linear.reserve(expectedPixels);

    size_t pos = 0;
    while (pos < srcSize && linear.size() < expectedPixels) {
        const uint8_t tag = src[pos++];
        if ((tag & 0x80u) != 0) {
            const size_t count = static_cast<size_t>(tag & 0x7Fu) + 1u;
            if (pos + 4u > srcSize || linear.size() + count > expectedPixels) {
                return false;
            }
            const uint32_t px = readLe32(src + pos);
            pos += 4u;
            linear.insert(linear.end(), count, px);
        } else {
            const size_t count = static_cast<size_t>(tag) + 1u;
            if (pos + count * 4u > srcSize || linear.size() + count > expectedPixels) {
                return false;
            }
            for (size_t k = 0; k < count; ++k) {
                linear.push_back(readLe32(src + pos));
                pos += 4u;
            }
        }
    }
    if (linear.size() != expectedPixels || pos != srcSize) {
        return false;
    }

    for (uint32_t y = 0; y < th; ++y) {
        uint32_t* row = dstFrame + static_cast<size_t>(ty + y) * kDrcWidth + tx;
        std::memcpy(row, linear.data() + static_cast<size_t>(y) * tw, tw * sizeof(uint32_t));
    }
    return true;
}

void compressBytesLz77(const uint8_t* src, size_t len, std::vector<uint8_t>& out) {
    std::vector<uint8_t> literals;
    auto flushLiterals = [&]() {
        size_t off = 0;
        while (off < literals.size()) {
            const size_t chunk = std::min<size_t>(128u, literals.size() - off);
            out.push_back(static_cast<uint8_t>(chunk - 1u));
            out.insert(out.end(), literals.begin() + static_cast<ptrdiff_t>(off), literals.begin() + static_cast<ptrdiff_t>(off + chunk));
            off += chunk;
        }
        literals.clear();
    };

    size_t i = 0;
    while (i < len) {
        size_t bestLen = 0;
        size_t bestDist = 0;
        const size_t maxWindow = std::min<size_t>(i, 4096u);
        const size_t maxMatch = std::min<size_t>(130u, len - i);
        if (maxMatch >= 3u) {
            for (size_t dist = 1; dist <= maxWindow; ++dist) {
                if (src[i - dist] != src[i] || src[i - dist + 1] != src[i + 1] || src[i - dist + 2] != src[i + 2]) {
                    continue;
                }
                size_t m = 3;
                while (m < maxMatch && src[i - dist + m] == src[i + m]) {
                    ++m;
                }
                if (m > bestLen) {
                    bestLen = m;
                    bestDist = dist;
                    if (bestLen == maxMatch) break;
                }
            }
        }
        if (bestLen >= 3u) {
            flushLiterals();
            out.push_back(static_cast<uint8_t>(0x80u | (bestLen - 3u)));
            writeLe16(out, static_cast<uint16_t>(bestDist));
            i += bestLen;
        } else {
            literals.push_back(src[i++]);
        }
    }
    flushLiterals();
}

bool decompressBytesLz77(const uint8_t* src, size_t srcSize, size_t expectedOut, std::vector<uint8_t>& out) {
    out.clear();
    out.reserve(expectedOut);
    size_t pos = 0;
    while (pos < srcSize && out.size() < expectedOut) {
        const uint8_t tag = src[pos++];
        if ((tag & 0x80u) != 0) {
            const size_t matchLen = static_cast<size_t>(tag & 0x7Fu) + 3u;
            if (pos + 2u > srcSize) return false;
            const size_t dist = readLe16(src + pos);
            pos += 2u;
            if (dist == 0 || dist > out.size() || out.size() + matchLen > expectedOut) {
                return false;
            }
            for (size_t k = 0; k < matchLen; ++k) {
                out.push_back(out[out.size() - dist]);
            }
        } else {
            const size_t litLen = static_cast<size_t>(tag) + 1u;
            if (pos + litLen > srcSize || out.size() + litLen > expectedOut) {
                return false;
            }
            out.insert(out.end(), src + pos, src + pos + litLen);
            pos += litLen;
        }
    }
    return out.size() == expectedOut && pos == srcSize;
}

template <typename Fn>
std::vector<uint8_t> encodeFrameTiles(const uint32_t* curr, const uint32_t* prev, bool forceKeyframe, uint16_t& outFlags, Fn&& tileCompressor) {
    struct TileBlob {
        uint16_t x, y, w, h;
        std::vector<uint8_t> bytes;
    };
    std::vector<TileBlob> dirty;
    const bool usePrev = (!forceKeyframe && prev != nullptr);

    for (uint32_t ty = 0; ty < kDrcHeight; ty += kTileSize) {
        const uint32_t th = std::min(kTileSize, kDrcHeight - ty);
        for (uint32_t tx = 0; tx < kDrcWidth; tx += kTileSize) {
            const uint32_t tw = std::min(kTileSize, kDrcWidth - tx);
            if (!usePrev || tileChanged(curr, prev, tx, ty, tw, th)) {
                TileBlob tb;
                tb.x = static_cast<uint16_t>(tx);
                tb.y = static_cast<uint16_t>(ty);
                tb.w = static_cast<uint16_t>(tw);
                tb.h = static_cast<uint16_t>(th);
                tileCompressor(curr, tx, ty, tw, th, tb.bytes);
                dirty.push_back(std::move(tb));
            }
        }
    }

    outFlags = FlagTiled | (usePrev ? FlagDelta : FlagKeyframe);
    std::vector<uint8_t> payload;
    writeLe16(payload, static_cast<uint16_t>(dirty.size()));
    for (const auto& tb : dirty) {
        writeLe16(payload, tb.x);
        writeLe16(payload, tb.y);
        writeLe16(payload, tb.w);
        writeLe16(payload, tb.h);
        writeLe32(payload, static_cast<uint32_t>(tb.bytes.size()));
        payload.insert(payload.end(), tb.bytes.begin(), tb.bytes.end());
    }
    return payload;
}

bool parseNextPacket(std::vector<uint8_t>& rxBuf, DrcPacketHeader& outHdr, std::vector<uint8_t>& outPayload) {
    while (rxBuf.size() >= kHeaderBytes) {
        const uint32_t magic = readLe32(rxBuf.data());
        if (magic != kPacketMagic) {
            // Resync by discarding 1 byte
            rxBuf.erase(rxBuf.begin());
            continue;
        }
        outHdr.magic = magic;
        outHdr.type = static_cast<DrcPacketType>(readLe16(rxBuf.data() + 4u));
        outHdr.flags = readLe16(rxBuf.data() + 6u);
        outHdr.seq = readLe32(rxBuf.data() + 8u);
        outHdr.payloadSize = readLe32(rxBuf.data() + 12u);
        outHdr.crc32 = readLe32(rxBuf.data() + 16u);

        if (outHdr.payloadSize > 16u * 1024u * 1024u) {
            rxBuf.erase(rxBuf.begin(), rxBuf.begin() + 4);
            continue;
        }
        if (rxBuf.size() < kHeaderBytes + outHdr.payloadSize) {
            return false;
        }
        outPayload.assign(rxBuf.begin() + static_cast<ptrdiff_t>(kHeaderBytes),
                          rxBuf.begin() + static_cast<ptrdiff_t>(kHeaderBytes + outHdr.payloadSize));
        rxBuf.erase(rxBuf.begin(), rxBuf.begin() + static_cast<ptrdiff_t>(kHeaderBytes + outHdr.payloadSize));

        const uint32_t actualCrc = crc32(outPayload.data(), outPayload.size());
        if (actualCrc != outHdr.crc32) {
            continue;
        }
        return true;
    }
    return false;
}

} // namespace

uint32_t crc32(const uint8_t* data, size_t size) {
    uint32_t c = 0xFFFFFFFFu;
    for (size_t i = 0; i < size; ++i) {
        c ^= data[i];
        for (int b = 0; b < 8; ++b) {
            const uint32_t mask = static_cast<uint32_t>(-(static_cast<int32_t>(c & 1u)));
            c = (c >> 1) ^ (0xEDB88320u & mask);
        }
    }
    return ~c;
}

std::vector<uint8_t> encodeFrameTiledRle(const uint32_t* currRgba, const uint32_t* prevRgba, bool forceKeyframe, uint16_t& outFlags) {
    return encodeFrameTiles(currRgba, prevRgba, forceKeyframe, outFlags, compressTileRlePixels);
}

std::vector<uint8_t> encodeFrameTiledLz(const uint32_t* currRgba, const uint32_t* prevRgba, bool forceKeyframe, uint16_t& outFlags) {
    return encodeFrameTiles(currRgba, prevRgba, forceKeyframe, outFlags,
                            [](const uint32_t* curr, uint32_t tx, uint32_t ty, uint32_t tw, uint32_t th, std::vector<uint8_t>& out) {
                                std::vector<uint8_t> raw;
                                raw.reserve(static_cast<size_t>(tw) * th * 4u);
                                for (uint32_t y = 0; y < th; ++y) {
                                    const uint8_t* row = reinterpret_cast<const uint8_t*>(curr + static_cast<size_t>(ty + y) * kDrcWidth + tx);
                                    raw.insert(raw.end(), row, row + tw * 4u);
                                }
                                compressBytesLz77(raw.data(), raw.size(), out);
                            });
}

bool decodeFrameTiledRle(const uint8_t* payload, size_t size, uint32_t* ioFramebuffer) {
    if (!payload || size < 2u || !ioFramebuffer) return false;
    const uint16_t tileCount = readLe16(payload);
    size_t pos = 2u;
    for (uint16_t t = 0; t < tileCount; ++t) {
        if (pos + 12u > size) return false;
        const uint16_t tx = readLe16(payload + pos);
        const uint16_t ty = readLe16(payload + pos + 2u);
        const uint16_t tw = readLe16(payload + pos + 4u);
        const uint16_t th = readLe16(payload + pos + 6u);
        const uint32_t bytesLen = readLe32(payload + pos + 8u);
        pos += 12u;
        if (pos + bytesLen > size || tx + tw > kDrcWidth || ty + th > kDrcHeight) {
            return false;
        }
        if (!decompressTileRlePixels(payload + pos, bytesLen, tx, ty, tw, th, ioFramebuffer)) {
            return false;
        }
        pos += bytesLen;
    }
    return pos == size;
}

bool decodeFrameTiledLz(const uint8_t* payload, size_t size, uint32_t* ioFramebuffer) {
    if (!payload || size < 2u || !ioFramebuffer) return false;
    const uint16_t tileCount = readLe16(payload);
    size_t pos = 2u;
    std::vector<uint8_t> tileRaw;
    for (uint16_t t = 0; t < tileCount; ++t) {
        if (pos + 12u > size) return false;
        const uint16_t tx = readLe16(payload + pos);
        const uint16_t ty = readLe16(payload + pos + 2u);
        const uint16_t tw = readLe16(payload + pos + 4u);
        const uint16_t th = readLe16(payload + pos + 6u);
        const uint32_t bytesLen = readLe32(payload + pos + 8u);
        pos += 12u;
        if (pos + bytesLen > size || tx + tw > kDrcWidth || ty + th > kDrcHeight) {
            return false;
        }
        const size_t expectedRaw = static_cast<size_t>(tw) * th * 4u;
        if (!decompressBytesLz77(payload + pos, bytesLen, expectedRaw, tileRaw)) {
            return false;
        }
        for (uint32_t y = 0; y < th; ++y) {
            uint8_t* dstRow = reinterpret_cast<uint8_t*>(ioFramebuffer + static_cast<size_t>(ty + y) * kDrcWidth + tx);
            std::memcpy(dstRow, tileRaw.data() + static_cast<size_t>(y) * tw * 4u, tw * 4u);
        }
        pos += bytesLen;
    }
    return pos == size;
}

std::vector<uint8_t> serializePacket(DrcPacketType type, uint16_t flags, uint32_t seq, const uint8_t* payload, size_t payloadSize) {
    std::vector<uint8_t> pkt;
    pkt.reserve(kHeaderBytes + payloadSize);
    writeLe32(pkt, kPacketMagic);
    writeLe16(pkt, static_cast<uint16_t>(type));
    writeLe16(pkt, flags);
    writeLe32(pkt, seq);
    writeLe32(pkt, static_cast<uint32_t>(payloadSize));
    const uint32_t c = (payload && payloadSize > 0) ? crc32(payload, payloadSize) : crc32(nullptr, 0);
    writeLe32(pkt, c);
    if (payload && payloadSize > 0) {
        pkt.insert(pkt.end(), payload, payload + payloadSize);
    }
    return pkt;
}

// ---------------- DrcHost ----------------

DrcHost::DrcHost() {
    ensureNetworkInit();
    prevFrame_.resize(kFramePixelCount, 0u);
}

DrcHost::~DrcHost() {
    stop();
}

bool DrcHost::startLan(uint16_t tcpStreamPort, uint16_t discoveryPort, const std::string& hostName) {
    stop();
    hostName_ = hostName;

    // 1. TCP stream listener
    NativeSock tcp = ::socket(AF_INET, SOCK_STREAM, IPPROTO_TCP);
    if (tcp == kNativeInvalid) {
        return false;
    }
    int reuse = 1;
    setsockopt(tcp, SOL_SOCKET, SO_REUSEADDR, reinterpret_cast<const char*>(&reuse), sizeof(reuse));

    sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_addr.s_addr = htonl(INADDR_ANY);
    addr.sin_port = htons(tcpStreamPort);
    if (::bind(tcp, reinterpret_cast<const sockaddr*>(&addr), sizeof(addr)) != 0 ||
        ::listen(tcp, 4) != 0) {
        closeNativeSocket(reinterpret_cast<intptr_t&>(tcp));
        return false;
    }

    sockaddr_in boundAddr{};
    SockLen boundLen = sizeof(boundAddr);
    if (getsockname(tcp, reinterpret_cast<sockaddr*>(&boundAddr), &boundLen) == 0) {
        boundTcpPort_ = ntohs(boundAddr.sin_port);
    }
    listenSock_ = fromNative(tcp);
    setNonBlocking(listenSock_);

    // 2. UDP discovery responder
    NativeSock udp = ::socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (udp != kNativeInvalid) {
        setsockopt(udp, SOL_SOCKET, SO_REUSEADDR, reinterpret_cast<const char*>(&reuse), sizeof(reuse));
        sockaddr_in dAddr{};
        dAddr.sin_family = AF_INET;
        dAddr.sin_addr.s_addr = htonl(INADDR_ANY);
        dAddr.sin_port = htons(discoveryPort);
        if (::bind(udp, reinterpret_cast<const sockaddr*>(&dAddr), sizeof(dAddr)) == 0) {
            SockLen dLen = sizeof(dAddr);
            if (getsockname(udp, reinterpret_cast<sockaddr*>(&dAddr), &dLen) == 0) {
                boundDiscoveryPort_ = ntohs(dAddr.sin_port);
            }
            discoverySock_ = fromNative(udp);
            setNonBlocking(discoverySock_);
        } else {
            intptr_t tmp = fromNative(udp);
            closeNativeSocket(tmp);
        }
    }

    return true;
}

void DrcHost::stop() {
    closeNativeSocket(clientSock_);
    closeNativeSocket(listenSock_);
    closeNativeSocket(discoverySock_);
    boundTcpPort_ = 0u;
    boundDiscoveryPort_ = 0u;
    rxBuffer_.clear();
    hasPrevFrame_ = false;
}

void DrcHost::setRelaySender(RelaySendCallback cb) {
    std::lock_guard<std::mutex> lock(mutex_);
    relaySender_ = std::move(cb);
}

bool DrcHost::pushRelayBytes(const uint8_t* data, size_t size) {
    if (!data || size == 0) return false;
    rxBuffer_.insert(rxBuffer_.end(), data, data + size);
    processRxBuffer();
    return true;
}

bool DrcHost::hasClient() const {
    return clientSock_ >= 0 || static_cast<bool>(relaySender_);
}

std::string DrcHost::formatDiscoveryResponse() const {
    return std::string(kHostResponsePrefix) + "|" + std::to_string(boundTcpPort_) + "|" + hostName_;
}

void DrcHost::poll(uint32_t timeoutMs) {
    // Discovery UDP
    if (discoverySock_ >= 0) {
        if (timeoutMs > 0 && clientSock_ < 0) {
            waitSocketReadable(discoverySock_, timeoutMs);
        }
        char dgram[256]{};
        sockaddr_in from{};
        SockLen fromLen = sizeof(from);
        const int n = ::recvfrom(toNative(discoverySock_), dgram, sizeof(dgram) - 1, 0,
                                 reinterpret_cast<sockaddr*>(&from), &fromLen);
        if (n > 0) {
            dgram[n] = '\0';
            if (std::string(dgram).find(kDiscoverMagic) != std::string::npos) {
                const std::string reply = formatDiscoveryResponse();
                ::sendto(toNative(discoverySock_), reply.data(), static_cast<int>(reply.size()), 0,
                         reinterpret_cast<const sockaddr*>(&from), fromLen);
            }
        }
    }

    // Accept pending TCP client
    if (listenSock_ >= 0) {
        sockaddr_in peer{};
        SockLen peerLen = sizeof(peer);
        NativeSock accepted = ::accept(toNative(listenSock_), reinterpret_cast<sockaddr*>(&peer), &peerLen);
        if (accepted != kNativeInvalid) {
            closeNativeSocket(clientSock_);
            clientSock_ = fromNative(accepted);
            setNonBlocking(clientSock_);
            setTcpNoDelay(clientSock_);
            rxBuffer_.clear();
            hasPrevFrame_ = false;
        }
    }

    // Read incoming client packets
    if (clientSock_ >= 0) {
        if (timeoutMs > 0) {
            waitSocketReadable(clientSock_, timeoutMs);
        }
        uint8_t tmp[4096];
        for (;;) {
            const int n = ::recv(toNative(clientSock_), reinterpret_cast<char*>(tmp), sizeof(tmp), 0);
            if (n > 0) {
                rxBuffer_.insert(rxBuffer_.end(), tmp, tmp + n);
            } else if (n == 0) {
                closeNativeSocket(clientSock_);
                break;
            } else {
                if (!lastErrorWouldBlock()) {
                    closeNativeSocket(clientSock_);
                }
                break;
            }
        }
        processRxBuffer();
    }
}

void DrcHost::processRxBuffer() {
    DrcPacketHeader hdr{};
    std::vector<uint8_t> payload;
    while (parseNextPacket(rxBuffer_, hdr, payload)) {
        handlePacket(hdr, payload.data());
    }
}

void DrcHost::handlePacket(const DrcPacketHeader& hdr, const uint8_t* payload) {
    if (hdr.type == DrcPacketType::INPUT_STATE && hdr.payloadSize >= 49u) {
        DrcInputState st{};
        size_t off = 0;
        st.touchX = readFloatLe(payload + off); off += 4;
        st.touchY = readFloatLe(payload + off); off += 4;
        st.touchDown = (payload[off++] != 0);
        st.buttonsMask = readLe32(payload + off); off += 4;
        st.lx = readFloatLe(payload + off); off += 4;
        st.ly = readFloatLe(payload + off); off += 4;
        st.rx = readFloatLe(payload + off); off += 4;
        st.ry = readFloatLe(payload + off); off += 4;
        st.gyroX = readFloatLe(payload + off); off += 4;
        st.gyroY = readFloatLe(payload + off); off += 4;
        st.gyroZ = readFloatLe(payload + off); off += 4;
        st.accelX = readFloatLe(payload + off); off += 4;
        st.accelY = readFloatLe(payload + off); off += 4;
        st.accelZ = readFloatLe(payload + off);

        std::lock_guard<std::mutex> lock(mutex_);
        latestInput_ = st;
        inputQueue_.push_back(st);
        ++inputPacketsReceived_;
    } else if (hdr.type == DrcPacketType::GYRO_ACCEL && hdr.payloadSize >= 24u) {
        std::lock_guard<std::mutex> lock(mutex_);
        latestInput_.gyroX = readFloatLe(payload + 0u);
        latestInput_.gyroY = readFloatLe(payload + 4u);
        latestInput_.gyroZ = readFloatLe(payload + 8u);
        latestInput_.accelX = readFloatLe(payload + 12u);
        latestInput_.accelY = readFloatLe(payload + 16u);
        latestInput_.accelZ = readFloatLe(payload + 20u);
        ++gyroPacketsReceived_;
    } else if (hdr.type == DrcPacketType::PING && hdr.payloadSize >= 8u) {
        const auto pong = serializePacket(DrcPacketType::PONG, FlagNone, hdr.seq, payload, 8u);
        sendRawBytes(pong.data(), pong.size());
    }
}

bool DrcHost::sendRawBytes(const uint8_t* data, size_t size) {
    bool ok = false;
    if (clientSock_ >= 0) {
        ok = sendAllSocket(clientSock_, data, size);
    }
    RelaySendCallback cb;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        cb = relaySender_;
    }
    if (cb) {
        ok = cb(data, size) || ok;
    }
    return ok;
}

bool DrcHost::sendFrame(const uint32_t* rgba854x480, bool useLz, bool forceKeyframe) {
    if (!rgba854x480) return false;
    uint16_t flags = 0;
    const uint32_t* prevPtr = hasPrevFrame_ ? prevFrame_.data() : nullptr;
    const std::vector<uint8_t> payload = useLz
        ? encodeFrameTiledLz(rgba854x480, prevPtr, forceKeyframe, flags)
        : encodeFrameTiledRle(rgba854x480, prevPtr, forceKeyframe, flags);

    const DrcPacketType type = useLz ? DrcPacketType::FRAME_RGBA_LZ : DrcPacketType::FRAME_RGBA_RLE;
    const auto pkt = serializePacket(type, flags, ++frameSeq_, payload.data(), payload.size());
    if (!sendRawBytes(pkt.data(), pkt.size())) {
        return false;
    }
    std::memcpy(prevFrame_.data(), rgba854x480, kFramePixelCount * sizeof(uint32_t));
    hasPrevFrame_ = true;
    return true;
}

bool DrcHost::sendAudio(const int16_t* pcm, uint16_t frameCount, uint32_t sampleRate, uint16_t channels) {
    if (!pcm || frameCount == 0 || channels == 0) return false;
    const size_t sampleCount = static_cast<size_t>(frameCount) * channels;
    std::vector<uint8_t> payload;
    payload.reserve(8u + sampleCount * 2u);
    writeLe32(payload, sampleRate);
    writeLe16(payload, channels);
    writeLe16(payload, frameCount);
    for (size_t i = 0; i < sampleCount; ++i) {
        writeLe16(payload, static_cast<uint16_t>(pcm[i]));
    }
    const auto pkt = serializePacket(DrcPacketType::AUDIO_PCM, FlagNone, ++audioSeq_, payload.data(), payload.size());
    return sendRawBytes(pkt.data(), pkt.size());
}

bool DrcHost::sendPing(uint64_t timestampUs) {
    std::vector<uint8_t> payload;
    writeLe64(payload, timestampUs);
    const auto pkt = serializePacket(DrcPacketType::PING, FlagNone, ++pingSeq_, payload.data(), payload.size());
    return sendRawBytes(pkt.data(), pkt.size());
}

bool DrcHost::popInputEvent(DrcInputState& outState) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (inputQueue_.empty()) return false;
    outState = inputQueue_.front();
    inputQueue_.pop_front();
    return true;
}

DrcInputState DrcHost::latestInput() const {
    std::lock_guard<std::mutex> lock(mutex_);
    return latestInput_;
}

// ---------------- DrcClient ----------------

DrcClient::DrcClient() {
    ensureNetworkInit();
    framebuffer_.resize(kFramePixelCount, 0u);
}

DrcClient::~DrcClient() {
    disconnect();
}

std::vector<DrcDiscoveredHost> DrcClient::discoverHosts(uint32_t timeoutMs, uint16_t discoveryPort, const std::string& targetAddr) {
    ensureNetworkInit();
    std::vector<DrcDiscoveredHost> found;

    NativeSock udp = ::socket(AF_INET, SOCK_DGRAM, IPPROTO_UDP);
    if (udp == kNativeInvalid) return found;

    int bcast = 1;
    setsockopt(udp, SOL_SOCKET, SO_BROADCAST, reinterpret_cast<const char*>(&bcast), sizeof(bcast));
    sockaddr_in localAddr{};
    localAddr.sin_family = AF_INET;
    localAddr.sin_addr.s_addr = htonl(INADDR_ANY);
    localAddr.sin_port = htons(0);
    ::bind(udp, reinterpret_cast<const sockaddr*>(&localAddr), sizeof(localAddr));

    intptr_t sockH = fromNative(udp);
    setNonBlocking(sockH);

    sockaddr_in dst{};
    dst.sin_family = AF_INET;
    dst.sin_port = htons(discoveryPort);
    inet_pton(AF_INET, targetAddr.c_str(), &dst.sin_addr);

    const int sentBytes = ::sendto(udp, kDiscoverMagic, static_cast<int>(std::strlen(kDiscoverMagic)), 0,
                                   reinterpret_cast<const sockaddr*>(&dst), sizeof(dst));
    if (sentBytes <= 0) {
        closeNativeSocket(sockH);
        return found;
    }

    if (waitSocketReadable(sockH, timeoutMs)) {
        for (;;) {
            char buf[256]{};
            sockaddr_in from{};
            SockLen fromLen = sizeof(from);
            const int n = ::recvfrom(udp, buf, sizeof(buf) - 1, 0,
                                     reinterpret_cast<sockaddr*>(&from), &fromLen);
            if (n <= 0) break;
            buf[n] = '\0';
            char ipStr[INET_ADDRSTRLEN]{};
            inet_ntop(AF_INET, &from.sin_addr, ipStr, sizeof(ipStr));
            DrcDiscoveredHost host;
            if (parseDiscoveryResponse(std::string(buf), ipStr, host)) {
                found.push_back(std::move(host));
            }
        }
    }

    closeNativeSocket(sockH);
    return found;
}

bool DrcClient::parseDiscoveryResponse(const std::string& response, const std::string& senderIp, DrcDiscoveredHost& outHost) {
    const std::string prefix = std::string(kHostResponsePrefix) + "|";
    if (response.rfind(prefix, 0) != 0) {
        return false;
    }
    const size_t sep2 = response.find('|', prefix.size());
    if (sep2 == std::string::npos) {
        return false;
    }
    outHost.ip = senderIp;
    outHost.streamPort = static_cast<uint16_t>(std::stoi(response.substr(prefix.size(), sep2 - prefix.size())));
    outHost.hostName = response.substr(sep2 + 1);
    return true;
}

bool DrcClient::connectTcp(const std::string& hostIp, uint16_t port) {
    disconnect();
    NativeSock s = ::socket(AF_INET, SOCK_STREAM, IPPROTO_TCP);
    if (s == kNativeInvalid) return false;

    sockaddr_in addr{};
    addr.sin_family = AF_INET;
    addr.sin_port = htons(port);
    if (inet_pton(AF_INET, hostIp.c_str(), &addr.sin_addr) != 1) {
        intptr_t tmp = fromNative(s);
        closeNativeSocket(tmp);
        return false;
    }
    if (::connect(s, reinterpret_cast<const sockaddr*>(&addr), sizeof(addr)) != 0) {
        intptr_t tmp = fromNative(s);
        closeNativeSocket(tmp);
        return false;
    }

    sock_ = fromNative(s);
    setNonBlocking(sock_);
    setTcpNoDelay(sock_);
    return true;
}

void DrcClient::disconnect() {
    closeNativeSocket(sock_);
    rxBuffer_.clear();
}

bool DrcClient::isConnected() const {
    return sock_ >= 0 || static_cast<bool>(relaySender_);
}

void DrcClient::setRelaySender(RelaySendCallback cb) {
    std::lock_guard<std::mutex> lock(mutex_);
    relaySender_ = std::move(cb);
}

bool DrcClient::pushRelayBytes(const uint8_t* data, size_t size) {
    if (!data || size == 0) return false;
    rxBuffer_.insert(rxBuffer_.end(), data, data + size);
    processRxBuffer();
    return true;
}

void DrcClient::poll(uint32_t timeoutMs) {
    if (sock_ >= 0) {
        if (timeoutMs > 0) {
            waitSocketReadable(sock_, timeoutMs);
        }
        uint8_t tmp[16384];
        for (;;) {
            const int n = ::recv(toNative(sock_), reinterpret_cast<char*>(tmp), sizeof(tmp), 0);
            if (n > 0) {
                rxBuffer_.insert(rxBuffer_.end(), tmp, tmp + n);
            } else if (n == 0) {
                closeNativeSocket(sock_);
                break;
            } else {
                if (!lastErrorWouldBlock()) {
                    closeNativeSocket(sock_);
                }
                break;
            }
        }
        processRxBuffer();
    }
}

void DrcClient::processRxBuffer() {
    DrcPacketHeader hdr{};
    std::vector<uint8_t> payload;
    while (parseNextPacket(rxBuffer_, hdr, payload)) {
        handlePacket(hdr, payload.data());
    }
}

void DrcClient::handlePacket(const DrcPacketHeader& hdr, const uint8_t* payload) {
    if (hdr.type == DrcPacketType::FRAME_RGBA_RLE) {
        if (decodeFrameTiledRle(payload, hdr.payloadSize, framebuffer_.data())) {
            ++framesReceived_;
        }
    } else if (hdr.type == DrcPacketType::FRAME_RGBA_LZ) {
        if (decodeFrameTiledLz(payload, hdr.payloadSize, framebuffer_.data())) {
            ++framesReceived_;
        }
    } else if (hdr.type == DrcPacketType::AUDIO_PCM && hdr.payloadSize >= 8u) {
        DrcAudioChunk chunk;
        chunk.sampleRate = readLe32(payload);
        chunk.channels = readLe16(payload + 4u);
        const uint16_t frameCount = readLe16(payload + 6u);
        const size_t totalSamples = static_cast<size_t>(frameCount) * chunk.channels;
        if (hdr.payloadSize >= 8u + totalSamples * 2u) {
            chunk.samples.resize(totalSamples);
            for (size_t i = 0; i < totalSamples; ++i) {
                chunk.samples[i] = static_cast<int16_t>(readLe16(payload + 8u + i * 2u));
            }
            std::lock_guard<std::mutex> lock(mutex_);
            audioQueue_.push_back(std::move(chunk));
        }
    } else if (hdr.type == DrcPacketType::PING && hdr.payloadSize >= 8u) {
        const auto pong = serializePacket(DrcPacketType::PONG, FlagNone, hdr.seq, payload, 8u);
        sendRawBytes(pong.data(), pong.size());
    } else if (hdr.type == DrcPacketType::PONG && hdr.payloadSize >= 8u) {
        lastPongTimestampUs_ = readLe64(payload);
        ++pongsReceived_;
    }
}

bool DrcClient::sendRawBytes(const uint8_t* data, size_t size) {
    bool ok = false;
    if (sock_ >= 0) {
        ok = sendAllSocket(sock_, data, size);
    }
    RelaySendCallback cb;
    {
        std::lock_guard<std::mutex> lock(mutex_);
        cb = relaySender_;
    }
    if (cb) {
        ok = cb(data, size) || ok;
    }
    return ok;
}

bool DrcClient::sendInput(const DrcInputState& state) {
    std::vector<uint8_t> payload;
    payload.reserve(49u);
    writeFloatLe(payload, state.touchX);
    writeFloatLe(payload, state.touchY);
    payload.push_back(state.touchDown ? 1u : 0u);
    writeLe32(payload, state.buttonsMask);
    writeFloatLe(payload, state.lx);
    writeFloatLe(payload, state.ly);
    writeFloatLe(payload, state.rx);
    writeFloatLe(payload, state.ry);
    writeFloatLe(payload, state.gyroX);
    writeFloatLe(payload, state.gyroY);
    writeFloatLe(payload, state.gyroZ);
    writeFloatLe(payload, state.accelX);
    writeFloatLe(payload, state.accelY);
    writeFloatLe(payload, state.accelZ);

    const auto pkt = serializePacket(DrcPacketType::INPUT_STATE, FlagNone, ++inputSeq_, payload.data(), payload.size());
    return sendRawBytes(pkt.data(), pkt.size());
}

bool DrcClient::sendGyroAccel(float gx, float gy, float gz, float ax, float ay, float az) {
    std::vector<uint8_t> payload;
    payload.reserve(24u);
    writeFloatLe(payload, gx);
    writeFloatLe(payload, gy);
    writeFloatLe(payload, gz);
    writeFloatLe(payload, ax);
    writeFloatLe(payload, ay);
    writeFloatLe(payload, az);

    const auto pkt = serializePacket(DrcPacketType::GYRO_ACCEL, FlagNone, ++gyroSeq_, payload.data(), payload.size());
    return sendRawBytes(pkt.data(), pkt.size());
}

bool DrcClient::sendPing(uint64_t timestampUs) {
    std::vector<uint8_t> payload;
    writeLe64(payload, timestampUs);
    const auto pkt = serializePacket(DrcPacketType::PING, FlagNone, ++pingSeq_, payload.data(), payload.size());
    return sendRawBytes(pkt.data(), pkt.size());
}

bool DrcClient::popAudioChunk(DrcAudioChunk& outChunk) {
    std::lock_guard<std::mutex> lock(mutex_);
    if (audioQueue_.empty()) return false;
    outChunk = std::move(audioQueue_.front());
    audioQueue_.pop_front();
    return true;
}

} // namespace storm::drc
