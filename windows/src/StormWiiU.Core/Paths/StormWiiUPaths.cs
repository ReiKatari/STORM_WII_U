// Copyright (c) 2026 STORM TEAM. All rights reserved.
// Licensed under the Mozilla Public License, Version 2.0 (MPL-2.0).

namespace StormWiiU.Core.Paths;

/// <summary>
/// Resolves user data directories for STORM WII U (%APPDATA%\STORM_WII_U or portable mode).
/// </summary>
public static class StormWiiUPaths
{
    private const string AppFolderName = "STORM_WII_U";
    private const string PortableMarkerFileName = "portable.txt";

    private static readonly Lazy<string> s_rootDirectory = new(ResolveRootDirectory);

    public static string RootDirectory => s_rootDirectory.Value;
    public static string SettingsFilePath => Path.Combine(RootDirectory, "settings.json");

    public static string RomsDirectory => Path.Combine(RootDirectory, "roms");
    public static string SavesDirectory => Path.Combine(RootDirectory, "saves");
    public static string StatesDirectory => Path.Combine(RootDirectory, "states");
    public static string BiosDirectory => Path.Combine(RootDirectory, "bios");
    public static string MlcDirectory => Path.Combine(BiosDirectory, "mlc01");
    public static string FontsDirectory => Path.Combine(BiosDirectory, "resources");
    public static string DefaultKeysFilePath => Path.Combine(BiosDirectory, "keys.txt");
    public static string PatchesDirectory => Path.Combine(RootDirectory, "patches");
    public static string CheatsDirectory => Path.Combine(RootDirectory, "cheats");
    public static string ConfigDirectory => Path.Combine(RootDirectory, "config");
    public static string CacheDirectory => Path.Combine(RootDirectory, "cache");
    public static string CoversDirectory => Path.Combine(CacheDirectory, "covers");
    public static string ScreenshotsDirectory => Path.Combine(RootDirectory, "screenshots");
    public static string LogsDirectory => Path.Combine(RootDirectory, "logs");

    public static string RetroAchievementsQueuePath => Path.Combine(ConfigDirectory, "ra_offline_queue.json");
    public static string LibraryCachePath => Path.Combine(CacheDirectory, "rom_library.json");

    public static void EnsureDirectories()
    {
        try
        {
            Directory.CreateDirectory(RootDirectory);
            Directory.CreateDirectory(RomsDirectory);
            Directory.CreateDirectory(SavesDirectory);
            Directory.CreateDirectory(StatesDirectory);
            Directory.CreateDirectory(BiosDirectory);
            Directory.CreateDirectory(PatchesDirectory);
            Directory.CreateDirectory(CheatsDirectory);
            Directory.CreateDirectory(ConfigDirectory);
            Directory.CreateDirectory(CacheDirectory);
            Directory.CreateDirectory(CoversDirectory);
            Directory.CreateDirectory(ScreenshotsDirectory);
            Directory.CreateDirectory(LogsDirectory);
            Directory.CreateDirectory(MlcDirectory);
            Directory.CreateDirectory(FontsDirectory);
            EnsureEmbeddedBiosAssetsCopied();
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[StormWiiUPaths] Warning: Failed to create directories: {ex.Message}");
        }
    }

    public static void EnsureEmbeddedBiosAssetsCopied()
    {
        try
        {
            string baseDir = AppContext.BaseDirectory;
            string[] candidateRoots =
            [
                Path.Combine(baseDir, "assets", "bios"),
                Path.Combine(baseDir, "bios"),
            ];
            foreach (string srcRoot in candidateRoots)
            {
                if (!Directory.Exists(srcRoot)) continue;
                foreach (string srcFile in Directory.EnumerateFiles(srcRoot, "*", SearchOption.AllDirectories))
                {
                    string rel = Path.GetRelativePath(srcRoot, srcFile);
                    if (string.IsNullOrWhiteSpace(rel) || rel.StartsWith("..", StringComparison.Ordinal)) continue;
                    string dstFile = Path.Combine(BiosDirectory, rel);
                    if (File.Exists(dstFile) && new FileInfo(dstFile).Length > 0) continue;
                    string? dstParent = Path.GetDirectoryName(dstFile);
                    if (!string.IsNullOrEmpty(dstParent)) Directory.CreateDirectory(dstParent);
                    File.Copy(srcFile, dstFile, overwrite: true);
                }
            }
        }
        catch (Exception ex)
        {
            Console.Error.WriteLine($"[StormWiiUPaths] Warning: Failed copying embedded BIOS assets: {ex.Message}");
        }
    }

    public static string GetSaveFilePath(string romPathOrKey)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(SavesDirectory, $"{safe}.sav");
    }

    public static string GetSaveStateFilePath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}");
    }

    public static string GetSaveStateThumbnailPath(string romPathOrKey, int slotIndex)
    {
        string safe = SanitizeFileKey(Path.GetFileNameWithoutExtension(romPathOrKey));
        return Path.Combine(StatesDirectory, $"{safe}.st{slotIndex}.png");
    }

    public static string GetCheatsFilePath(string romKey)
    {
        string safe = SanitizeFileKey(romKey);
        return Path.Combine(CheatsDirectory, $"{safe}.json");
    }

    public static string SanitizeFileKey(string raw)
    {
        if (string.IsNullOrWhiteSpace(raw)) return "STORM_ROM";
        char[] invalid = Path.GetInvalidFileNameChars();
        var chars = raw.Trim().ToCharArray();
        for (int i = 0; i < chars.Length; i++)
        {
            if (Array.IndexOf(invalid, chars[i]) >= 0) chars[i] = '_';
        }
        return new string(chars);
    }

    public static IReadOnlyList<string> DiscoverRomDirectories()
    {
        var discovered = new List<string> { RomsDirectory };

        if (OperatingSystem.IsWindows())
        {
            string userProfile = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
            string documents = Environment.GetFolderPath(Environment.SpecialFolder.MyDocuments);
            string downloads = Path.Combine(userProfile, "Downloads");

            string[] candidates =
            [
                Path.Combine(downloads, "Wii U"),
                Path.Combine(downloads, "WiiU"),
                Path.Combine(downloads, "Nintendo Wii U"),
                Path.Combine(downloads, "Nintendo Wii U eShop"),
                Path.Combine(downloads, "Nintendo Wii U Homebrew"),
                Path.Combine(documents, "ROMs", "Wii U"),
                Path.Combine(documents, "ROMs", "WiiU"),
                Path.Combine(documents, "Cemu", "roms"),
                Path.Combine(userProfile, "Emulation", "roms", "wiiu"),
                @"D:\ROMs\WiiU",
                @"D:\ROMs\Nintendo Wii U",
                @"E:\ROMs\WiiU",
                @"F:\ROMs\WiiU"
            ];

            foreach (string candidate in candidates)
            {
                if (Directory.Exists(candidate) && !discovered.Contains(candidate, StringComparer.OrdinalIgnoreCase))
                {
                    discovered.Add(candidate);
                }
            }
        }

        return discovered;
    }

    private static string ResolveRootDirectory()
    {
        string baseDirectory = AppContext.BaseDirectory;
        string dotPortableMarker = Path.Combine(baseDirectory, ".portable");
        if (File.Exists(dotPortableMarker))
        {
            return Path.Combine(baseDirectory, "data");
        }

        string portableMarker = Path.Combine(baseDirectory, PortableMarkerFileName);
        if (File.Exists(portableMarker))
        {
            return baseDirectory;
        }

        if (OperatingSystem.IsWindows())
        {
            string appData = Environment.GetFolderPath(Environment.SpecialFolder.ApplicationData);
            return Path.Combine(appData, AppFolderName);
        }

        string home = Environment.GetFolderPath(Environment.SpecialFolder.UserProfile);
        return Path.Combine(home, ".config", AppFolderName);
    }
}
