// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

using System.Text;
using Avalonia;
using Avalonia.Controls;
using Avalonia.Controls.ApplicationLifetimes;
using Avalonia.Threading;
using Storm.AuroraFluid.Kit.Icons;
using Storm.AuroraFluid.Kit.Platform;
using Storm.AuroraFluid.Kit.Themes;
using StormWiiU.Core.Configuration;
using StormWiiU.Core.Engine;
using StormWiiU.Core.Localization;
using StormWiiU.Core.Native;
using StormWiiU.Core.Paths;
using StormWiiU.UI;
using StormWiiU.UI.Windows;

namespace StormWiiU.Desktop;

internal static class Program
{
    [STAThread]
    public static int Main(string[] args)
    {
        if (args.Contains("--smoke-test", StringComparer.OrdinalIgnoreCase))
        {
            return RunSmokeTest();
        }

        using var singleInstance = new AuroraSingleInstanceService("WII_U");
        bool isPrimary = singleInstance.TryAcquireOrNotifyExisting(() =>
        {
            Dispatcher.UIThread.Post(() =>
            {
                if (Application.Current?.ApplicationLifetime is IClassicDesktopStyleApplicationLifetime desktop &&
                    desktop.MainWindow != null)
                {
                    var win = desktop.MainWindow;
                    if (!win.IsVisible) win.Show();
                    if (win.WindowState == WindowState.Minimized) win.WindowState = WindowState.Normal;
                    win.Activate();
                }
            });
        });

        if (!isPrimary)
        {
            return 0;
        }

        try
        {
            return BuildAvaloniaApp().StartWithClassicDesktopLifetime(args);
        }
        finally
        {
            try
            {
                if (NativeCoreBindings.IsAvailable) NativeCoreBindings.storm_wii_u_global_shutdown();
            }
            catch { }
        }
    }

    public static AppBuilder BuildAvaloniaApp()
    {
        int backendPref = 1;
        try { backendPref = GbcaSettingsStore.Load().GraphicsBackend; } catch { }
        Win32RenderingMode[] modes = backendPref == 0
            ? [
                Win32RenderingMode.AngleEgl,
                Win32RenderingMode.Wgl,
                Win32RenderingMode.Software
            ]
            : [
                Win32RenderingMode.Vulkan,
                Win32RenderingMode.AngleEgl,
                Win32RenderingMode.Wgl,
                Win32RenderingMode.Software
            ];

        var builder = AppBuilder.Configure<StormWiiUApp>()
            .UsePlatformDetect()
            .With(new Win32PlatformOptions
            {
                RenderingMode = modes,
                CompositionMode =
                [
                    Win32CompositionMode.WinUIComposition,
                    Win32CompositionMode.DirectComposition,
                    Win32CompositionMode.RedirectionSurface
                ]
            });

        return AuroraGpuBootstrap.ConfigureAuroraGpu(builder);
    }

    private static int RunSmokeTest()
    {
        Console.WriteLine($"=== STORM WII U {GbcaLoc.AppVersion} SMOKE TEST ===");

        // 1. Initialize Avalonia framework & verify StormWiiUMainWindow instantiation
        var lifetime = new ClassicDesktopStyleApplicationLifetime();
        BuildAvaloniaApp().SetupWithLifetime(lifetime);
        AuroraIconCatalog.VerifyZeroDuplicates();
        int iconCount = Enum.GetValues<AuroraIconKind>().Length;
        int themeCount = AuroraThemeManager.Instance.GetAvailableThemes().Count;
        Console.WriteLine($"[OK] Avalonia initialized | Icons={iconCount} | Themes={themeCount}");

        var mainWin = lifetime.MainWindow as StormWiiUMainWindow ?? new StormWiiUMainWindow();
        bool windowCreated = !string.IsNullOrWhiteSpace(mainWin.Title);
        Console.WriteLine($"[OK] MainWindow instantiated: '{mainWin.Title}'");

        // 2. Native storm_wii_u_core.dll P/Invoke verification + synthetic Wii U WUX/RPX frames (1280x720)
        bool coreAvail = NativeCoreBindings.IsAvailable;
        string coreVer = coreAvail ? NativeCoreBindings.GetVersionString() : "MISSING";
        Console.WriteLine($"[OK] Native Core: Available={coreAvail}, Version={coreVer}");
        if (!coreAvail)
        {
            Console.Error.WriteLine("[FAIL] storm_wii_u_core.dll failed to load.");
            return 2;
        }

        using var emu = new GbcaEmulatorSession();
        byte[] frameBuf = [];

        bool wuxOk = TestSyntheticRom(emu, MakeSyntheticWuxRom(), "smoke_wiiu.wux", StormCompilerMode.Auto, 1280, 720, ref frameBuf, out int wuxW, out int wuxH);
        bool accOk = TestSyntheticRom(emu, MakeSyntheticWuxRom(), "smoke_acc.wux", StormCompilerMode.Accuracy, 1280, 720, ref frameBuf, out int accW, out int accH);

        Console.WriteLine($"[OK] Synthetic Frame Tests: WiiU({wuxW}x{wuxH})={wuxOk}, Accuracy({accW}x{accH})={accOk}");

        // 3. Write JSON smoke report
        StormWiiUPaths.EnsureDirectories();
        string reportPath = Path.Combine(StormWiiUPaths.LogsDirectory, "smoke_test_report.json");
        string jsonReport = $$"""
        {
          "app": "STORM WII U",
          "version": "{{GbcaLoc.AppVersion}}",
          "avaloniaInitialized": true,
          "mainWindowTitle": "{{mainWin.Title}}",
          "nativeCoreAvailable": {{coreAvail.ToString().ToLowerInvariant()}},
          "nativeCoreVersion": "{{coreVer}}",
          "wiiuTest": { "passed": {{wuxOk.ToString().ToLowerInvariant()}}, "width": {{wuxW}}, "height": {{wuxH}} },
          "accuracyTest": { "passed": {{accOk.ToString().ToLowerInvariant()}}, "width": {{accW}}, "height": {{accH}} },
          "timestampUtc": "{{DateTime.UtcNow:O}}"
        }
        """;
        File.WriteAllText(reportPath, jsonReport, Encoding.UTF8);
        Console.WriteLine($"[OK] Smoke Report written: {reportPath}");

        bool allPassed = windowCreated && coreAvail && wuxOk && accOk;
        mainWin.Close();
        try { NativeCoreBindings.storm_wii_u_global_shutdown(); } catch { }
        Console.WriteLine(allPassed ? "=== ALL SMOKE TESTS PASSED (EXIT 0) ===" : "=== SMOKE TEST FAILED ===");
        return allPassed ? 0 : 1;
    }

    private static bool TestSyntheticRom(
        GbcaEmulatorSession emu,
        byte[] rom,
        string virtualName,
        StormCompilerMode mode,
        int expectedW,
        int expectedH,
        ref byte[] frameBuf,
        out int actualW,
        out int actualH)
    {
        actualW = 0;
        actualH = 0;
        if (!emu.LoadRomBufferForTest(rom, virtualName, mode)) return false;
        for (int f = 0; f < 8; f++)
        {
            if (!emu.RunSingleFrameForTest(out actualW, out actualH)) return false;
        }
        int copied = emu.CopyCurrentFrameBgra(ref frameBuf, out actualW, out actualH);
        return copied > 0 && actualW == expectedW && actualH == expectedH;
    }

    private static byte[] MakeSyntheticWuxRom()
    {
        byte[] rom = new byte[64];
        rom[0] = (byte)'W'; rom[1] = (byte)'U'; rom[2] = (byte)'X'; rom[3] = (byte)'0';
        rom[4] = 0x10; rom[5] = 0x20; rom[6] = 0x30; rom[7] = 0x40;
        return rom;
    }
}
