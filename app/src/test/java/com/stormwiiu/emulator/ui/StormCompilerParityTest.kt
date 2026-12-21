package com.stormwiiu.emulator.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Block 24 (E313) storm_compiler SIMD/scalar parity and Release optimization flag contract test.
 */
class StormCompilerParityTest {

    private fun resolveRepoRoot(): File {
        val candidates = listOf(File(".."), File("."))
        return candidates.firstOrNull { File(it, "core/src/storm_compiler.hpp").isFile }
            ?: error("Could not locate repo root from ${File(".").absolutePath}")
    }

    @Test
    fun stormCompilerParityKernelsCacheLineAlignmentAndReleaseFlagsPresent() {
        val root = resolveRepoRoot()
        val hpp = File(root, "core/src/storm_compiler.hpp").readText(Charsets.UTF_8)
        val cpp = File(root, "core/src/storm_compiler.cpp").readText(Charsets.UTF_8)
        val cmake = File(root, "core/CMakeLists.txt").readText(Charsets.UTF_8)

        assertTrue("Missing alignas(64) in storm_compiler.hpp", hpp.contains("alignas(64)"))
        assertTrue("FastMemCache must avoid atomic RMW fetch_add", !hpp.contains("hits_.fetch_add"))
        listOf(
            "swizzle_rgba_to_bgra_scalar",
            "blend_ghosting_row_scalar",
            "diff_segment_64_scalar",
            "xor_update_segment_64_scalar",
            "xor_restore_segment_64_scalar",
        ).forEach { sym ->
            assertTrue("storm_compiler_parity missing scalar reference $sym", hpp.contains(sym) && cpp.contains(sym))
        }
        assertTrue("Missing ARM64 NEON path", cpp.contains("arm_neon.h"))
        assertTrue("Missing x86_64 SSE2/AVX2 path", cpp.contains("emmintrin.h"))
        assertTrue("Missing MSVC /Gy flag", cmake.contains("/Gy"))
        assertTrue("Missing MSVC /OPT:REF flag", cmake.contains("/OPT:REF"))
        assertTrue("Missing MSVC /OPT:ICF flag", cmake.contains("/OPT:ICF"))
        assertTrue("Missing -Wl,--gc-sections flag", cmake.contains("--gc-sections"))
    }
}
