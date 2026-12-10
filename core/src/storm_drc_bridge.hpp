#pragma once

#include <array>
#include <cstddef>
#include <cstdint>
#include <deque>
#include <functional>
#include <mutex>
#include <string>
#include <vector>

namespace storm::drc {

static constexpr uint32_t kDrcWidth = 854u;
static constexpr uint32_t kDrcHeight = 480u;
static constexpr uint16_t kDefaultDiscoveryPort = 34810u;
static constexpr uint32_t kPacketMagic = 0x43524453u; // 'SDRC' in little-endian
static constexpr char kDiscoverMagic[] = "STORM_DRC_DISCOVER";
static constexpr char kHostResponsePrefix[] = "STORM_DRC_HOST";

enum class DrcPacketType : uint16_t {
    FRAME_RGBA_LZ  = 1,
    FRAME_RGBA_RLE = 2,
    AUDIO_PCM      = 3,
    INPUT_STATE    = 4,
    GYRO_ACCEL     = 5,
    PING           = 6,
    PONG           = 7
};

enum DrcPacketFlags : uint16_t {
    FlagNone     = 0,
    FlagKeyframe = 1u << 0,
    FlagDelta    = 1u << 1,
    FlagTiled    = 1u << 2
};

enum DrcButtonMask : uint32_t {
    BtnA         = 1u << 0,
    BtnB         = 1u << 1,
    BtnX         = 1u << 2,
    BtnY         = 1u << 3,
    BtnL         = 1u << 4,
    BtnR         = 1u << 5,
    BtnZL        = 1u << 6,
    BtnZR        = 1u << 7,
    BtnPlus      = 1u << 8,
    BtnMinus     = 1u << 9,
    BtnHome      = 1u << 10,
    BtnDpadUp    = 1u << 11,
    BtnDpadDown  = 1u << 12,
    BtnDpadLeft  = 1u << 13,
    BtnDpadRight = 1u << 14,
    BtnL3        = 1u << 15,
    BtnR3        = 1u << 16,
    BtnTv        = 1u << 17
};

struct DrcInputState {
    float touchX = 0.0f;
    float touchY = 0.0f;
    bool touchDown = false;
    uint32_t buttonsMask = 0u;
    float lx = 0.0f;
    float ly = 0.0f;
    float rx = 0.0f;
    float ry = 0.0f;
    float gyroX = 0.0f;
    float gyroY = 0.0f;
    float gyroZ = 0.0f;
    float accelX = 0.0f;
    float accelY = 0.0f;
    float accelZ = 0.0f;
};

struct DrcAudioChunk {
    uint32_t sampleRate = 48000u;
    uint16_t channels = 2u;
    std::vector<int16_t> samples;
};

struct DrcDiscoveredHost {
    std::string ip;
    uint16_t streamPort = 0u;
    std::string hostName;
};

struct DrcPacketHeader {
    uint32_t magic = kPacketMagic;
    DrcPacketType type = DrcPacketType::PING;
    uint16_t flags = 0u;
    uint32_t seq = 0u;
    uint32_t payloadSize = 0u;
    uint32_t crc32 = 0u;
};

using RelaySendCallback = std::function<bool(const uint8_t* data, size_t size)>;

// Low-level codec helpers (exposed for testing and direct relay use)
uint32_t crc32(const uint8_t* data, size_t size);
std::vector<uint8_t> encodeFrameTiledRle(const uint32_t* currRgba, const uint32_t* prevRgba, bool forceKeyframe, uint16_t& outFlags);
std::vector<uint8_t> encodeFrameTiledLz(const uint32_t* currRgba, const uint32_t* prevRgba, bool forceKeyframe, uint16_t& outFlags);
bool decodeFrameTiledRle(const uint8_t* payload, size_t size, uint32_t* ioFramebuffer);
bool decodeFrameTiledLz(const uint8_t* payload, size_t size, uint32_t* ioFramebuffer);

std::vector<uint8_t> serializePacket(DrcPacketType type, uint16_t flags, uint32_t seq, const uint8_t* payload, size_t payloadSize);

class DrcHost {
public:
    DrcHost();
    ~DrcHost();

    DrcHost(const DrcHost&) = delete;
    DrcHost& operator=(const DrcHost&) = delete;

    // Direct LAN socket transport (port 0 = OS ephemeral TCP port)
    bool startLan(uint16_t tcpStreamPort = 0u,
                  uint16_t discoveryPort = kDefaultDiscoveryPort,
                  const std::string& hostName = "STORM-WIIU-HOST");
    void stop();

    // Pluggable Relay transport (SGW Internet mode=drc_companion tunneling)
    void setRelaySender(RelaySendCallback cb);
    bool pushRelayBytes(const uint8_t* data, size_t size);

    // Poll discovery, accept TCP client, and read incoming input/gyro/ping packets
    void poll(uint32_t timeoutMs = 0u);

    bool hasClient() const;
    uint16_t boundTcpPort() const { return boundTcpPort_; }
    uint16_t boundDiscoveryPort() const { return boundDiscoveryPort_; }
    std::string formatDiscoveryResponse() const;

    // Host -> Client media & ping
    bool sendFrame(const uint32_t* rgba854x480, bool useLz = false, bool forceKeyframe = false);
    bool sendAudio(const int16_t* pcm, uint16_t frameCount, uint32_t sampleRate = 48000u, uint16_t channels = 2u);
    bool sendPing(uint64_t timestampUs);

    // Client -> Host telemetry
    bool popInputEvent(DrcInputState& outState);
    DrcInputState latestInput() const;
    uint64_t framesSent() const { return frameSeq_; }
    uint64_t inputPacketsReceived() const { return inputPacketsReceived_; }
    uint64_t gyroPacketsReceived() const { return gyroPacketsReceived_; }

private:
    bool sendRawBytes(const uint8_t* data, size_t size);
    void processRxBuffer();
    void handlePacket(const DrcPacketHeader& hdr, const uint8_t* payload);

    intptr_t listenSock_ = -1;
    intptr_t clientSock_ = -1;
    intptr_t discoverySock_ = -1;
    uint16_t boundTcpPort_ = 0u;
    uint16_t boundDiscoveryPort_ = 0u;
    std::string hostName_ = "STORM-WIIU-HOST";

    RelaySendCallback relaySender_;
    std::vector<uint8_t> rxBuffer_;
    std::vector<uint32_t> prevFrame_;
    bool hasPrevFrame_ = false;

    uint32_t frameSeq_ = 0u;
    uint32_t audioSeq_ = 0u;
    uint32_t pingSeq_ = 0u;
    uint64_t inputPacketsReceived_ = 0u;
    uint64_t gyroPacketsReceived_ = 0u;

    mutable std::mutex mutex_;
    DrcInputState latestInput_{};
    std::deque<DrcInputState> inputQueue_;
};

class DrcClient {
public:
    DrcClient();
    ~DrcClient();

    DrcClient(const DrcClient&) = delete;
    DrcClient& operator=(const DrcClient&) = delete;

    // LAN UDP discovery
    static std::vector<DrcDiscoveredHost> discoverHosts(uint32_t timeoutMs = 200u,
                                                        uint16_t discoveryPort = kDefaultDiscoveryPort,
                                                        const std::string& targetAddr = "255.255.255.255");
    static bool parseDiscoveryResponse(const std::string& response, const std::string& senderIp, DrcDiscoveredHost& outHost);

    // Direct LAN TCP connection
    bool connectTcp(const std::string& hostIp, uint16_t port);
    void disconnect();
    bool isConnected() const;

    // Pluggable Relay transport (SGW Internet mode=drc_companion)
    void setRelaySender(RelaySendCallback cb);
    bool pushRelayBytes(const uint8_t* data, size_t size);

    // Poll incoming video/audio/pong packets
    void poll(uint32_t timeoutMs = 0u);

    // Client -> Host telemetry
    bool sendInput(const DrcInputState& state);
    bool sendGyroAccel(float gx, float gy, float gz, float ax, float ay, float az);
    bool sendPing(uint64_t timestampUs);

    // Decoded output inspection
    const std::vector<uint32_t>& framebuffer() const { return framebuffer_; }
    uint64_t framesReceived() const { return framesReceived_; }
    bool popAudioChunk(DrcAudioChunk& outChunk);
    uint64_t pongsReceived() const { return pongsReceived_; }
    uint64_t lastPongTimestampUs() const { return lastPongTimestampUs_; }

private:
    bool sendRawBytes(const uint8_t* data, size_t size);
    void processRxBuffer();
    void handlePacket(const DrcPacketHeader& hdr, const uint8_t* payload);

    intptr_t sock_ = -1;
    RelaySendCallback relaySender_;
    std::vector<uint8_t> rxBuffer_;
    std::vector<uint32_t> framebuffer_;

    uint32_t inputSeq_ = 0u;
    uint32_t gyroSeq_ = 0u;
    uint32_t pingSeq_ = 0u;
    uint64_t framesReceived_ = 0u;
    uint64_t pongsReceived_ = 0u;
    uint64_t lastPongTimestampUs_ = 0u;

    mutable std::mutex mutex_;
    std::deque<DrcAudioChunk> audioQueue_;
};

} // namespace storm::drc
