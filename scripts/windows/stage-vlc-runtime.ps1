[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)][string]$ArchivePath,
    [Parameter(Mandatory = $true)][string]$DestinationPath
)

$ErrorActionPreference = "Stop"
$expectedSha256 = "fcf30850371ad10c9373cc4f0f4501e7dee49e3e9ae9f20c72fb2661a1ca6323"

if (-not (Test-Path -LiteralPath $ArchivePath -PathType Leaf)) {
    throw "VLC archive was not found: $ArchivePath"
}

$actualSha256 = (Get-FileHash -LiteralPath $ArchivePath -Algorithm SHA256).Hash.ToLowerInvariant()
if ($actualSha256 -ne $expectedSha256) {
    throw "VLC archive checksum mismatch. Expected $expectedSha256; got $actualSha256."
}

$extractRoot = Join-Path $env:TEMP ("mn-sonara-vlc-" + [guid]::NewGuid().ToString("N"))
try {
    New-Item -ItemType Directory -Path $extractRoot -Force | Out-Null
    Expand-Archive -LiteralPath $ArchivePath -DestinationPath $extractRoot -Force

    $libVlc = Get-ChildItem -LiteralPath $extractRoot -Filter "libvlc.dll" -File -Recurse |
        Select-Object -First 1
    if ($null -eq $libVlc) {
        throw "The verified VLC archive does not contain libvlc.dll."
    }

    $sourceRoot = $libVlc.Directory.FullName
    $pluginCategories = @(
        "access", "audio_filter", "audio_output", "codec", "control", "demux",
        "keystore", "logger", "meta_engine", "misc", "mux", "packetizer",
        "stream_extractor", "stream_filter"
    )

    if (Test-Path -LiteralPath $DestinationPath) {
        Remove-Item -LiteralPath $DestinationPath -Recurse -Force
    }
    New-Item -ItemType Directory -Path $DestinationPath -Force | Out-Null

    foreach ($fileName in @("libvlc.dll", "libvlccore.dll")) {
        $sourceFile = Join-Path $sourceRoot $fileName
        if (-not (Test-Path -LiteralPath $sourceFile -PathType Leaf)) {
            throw "Required VLC runtime file is missing: $fileName"
        }
        Copy-Item -LiteralPath $sourceFile -Destination $DestinationPath -Force
    }

    $pluginsDestination = Join-Path $DestinationPath "plugins"
    New-Item -ItemType Directory -Path $pluginsDestination -Force | Out-Null
    foreach ($category in $pluginCategories) {
        $sourceCategory = Join-Path (Join-Path $sourceRoot "plugins") $category
        if (-not (Test-Path -LiteralPath $sourceCategory -PathType Container)) {
            throw "Required VLC plugin category is missing: $category"
        }
        $categoryDestination = Join-Path $pluginsDestination $category
        New-Item -ItemType Directory -Path $categoryDestination -Force | Out-Null
        Copy-Item -Path (Join-Path $sourceCategory "*") -Destination $categoryDestination -Recurse -Force
    }

    # Sonara is an audio-only player. Remove video output/rendering, subtitle,
    # visualisation, casting/server and desktop GUI plugins that it never uses.
    $removePluginCategories = @(
        "access_output", "d3d11", "d3d9", "gui", "services_discovery", "spu",
        "stream_out", "text_renderer", "video_chroma", "video_filter",
        "video_output", "video_splitter", "visualization"
    )
    foreach ($category in $removePluginCategories) {
        $path = Join-Path $pluginsDestination $category
        if (Test-Path -LiteralPath $path) {
            Remove-Item -LiteralPath $path -Recurse -Force
        }
    }

    # Keep local files and HTTP/HTTPS access; discard unrelated capture,
    # disc, remote-desktop and broadcast access modules.
    $removeAccessPlugins = @(
        "libaccess_srt_plugin.dll", "libvnc_plugin.dll", "librist_plugin.dll",
        "libdcp_plugin.dll", "liblibbluray_plugin.dll", "libcdda_plugin.dll",
        "libdshow_plugin.dll", "libdtv_plugin.dll", "librtp_plugin.dll",
        "liblive555_plugin.dll", "libnfs_plugin.dll", "libdvdnav_plugin.dll",
        "libdvdread_plugin.dll", "libvcd_plugin.dll", "libsatip_plugin.dll",
        "libsftp_plugin.dll", "libsmb_plugin.dll"
    )
    foreach ($name in $removeAccessPlugins) {
        $path = Join-Path (Join-Path $pluginsDestination "access") $name
        if (Test-Path -LiteralPath $path) {
            Remove-Item -LiteralPath $path -Force
        }
    }

    # These are video encoders/decoders and subtitle codecs, not audio codecs.
    $removeCodecPlugins = @(
        "libx265_plugin.dll", "libx264_plugin.dll", "libx26410b_plugin.dll",
        "libdav1d_plugin.dll", "libaom_plugin.dll", "libvpx_plugin.dll",
        "libqsv_plugin.dll", "libdxva2_plugin.dll", "libd3d11va_plugin.dll",
        "liblibass_plugin.dll", "libzvbi_plugin.dll", "libaribsub_plugin.dll",
        "libwebvtt_plugin.dll", "libttml_plugin.dll", "libdvbsub_plugin.dll",
        "libkate_plugin.dll", "libsubsdec_plugin.dll", "libcc_plugin.dll",
        "libdmo_plugin.dll", "libcrystalhd_plugin.dll", "libspudec_plugin.dll",
        "libstl_plugin.dll", "libcvdsub_plugin.dll", "libsvcdsub_plugin.dll",
        "libtextst_plugin.dll", "librtpvideo_plugin.dll", "librawvideo_plugin.dll",
        "libtheora_plugin.dll"
    )
    foreach ($name in $removeCodecPlugins) {
        $path = Join-Path (Join-Path $pluginsDestination "codec") $name
        if (Test-Path -LiteralPath $path) {
            Remove-Item -LiteralPath $path -Force
        }
    }

    # HRTF data is used by VLC's spatializer; keep it in the audio-only build.
    $hrtfSource = Join-Path $sourceRoot "hrtfs"
    if (Test-Path -LiteralPath $hrtfSource -PathType Container) {
        Copy-Item -Path $hrtfSource -Destination $DestinationPath -Recurse -Force
    }

    $requiredFiles = @(
        "libvlc.dll",
        "libvlccore.dll",
        "plugins/access/libfilesystem_plugin.dll",
        "plugins/access/libhttp_plugin.dll",
        "plugins/access/libhttps_plugin.dll",
        "plugins/audio_output/libmmdevice_plugin.dll",
        "plugins/audio_filter/libequalizer_plugin.dll",
        "plugins/audio_filter/libspatializer_plugin.dll",
        "plugins/codec/libavcodec_plugin.dll",
        "plugins/codec/libfaad_plugin.dll",
        "plugins/codec/libflac_plugin.dll",
        "plugins/codec/libmpg123_plugin.dll",
        "plugins/codec/libopus_plugin.dll",
        "plugins/codec/libvorbis_plugin.dll",
        "plugins/demux/libmp4_plugin.dll",
        "plugins/demux/libogg_plugin.dll"
    )
    foreach ($relativePath in $requiredFiles) {
        $nativePath = $relativePath.Replace("/", [IO.Path]::DirectorySeparatorChar)
        if (-not (Test-Path -LiteralPath (Join-Path $DestinationPath $nativePath) -PathType Leaf)) {
            throw "The trimmed VLC runtime is missing a required audio component: $relativePath"
        }
    }

    $resourceRoot = Split-Path (Split-Path $DestinationPath -Parent) -Parent
    $licenseDirectory = Join-Path $resourceRoot "common/licenses"
    New-Item -ItemType Directory -Path $licenseDirectory -Force | Out-Null
    foreach ($noticeName in @("COPYING.txt", "AUTHORS.txt", "THANKS.txt")) {
        $noticeSource = Join-Path $sourceRoot $noticeName
        if (Test-Path -LiteralPath $noticeSource -PathType Leaf) {
            $noticeTarget = switch ($noticeName) {
                "COPYING.txt" { "VLC-COPYING.txt" }
                "AUTHORS.txt" { "VLC-AUTHORS.txt" }
                "THANKS.txt" { "VLC-THANKS.txt" }
            }
            Copy-Item -LiteralPath $noticeSource -Destination (Join-Path $licenseDirectory $noticeTarget) -Force
        }
    }
    $files = @(Get-ChildItem -LiteralPath $DestinationPath -File -Recurse)
    $totalBytes = ($files | Measure-Object Length -Sum).Sum
    Write-Output "VLC audio runtime staged: $($files.Count) files, $totalBytes bytes ($([math]::Round($totalBytes / 1MB, 1)) MiB)."
}
finally {
    if (Test-Path -LiteralPath $extractRoot) {
        Remove-Item -LiteralPath $extractRoot -Recurse -Force -ErrorAction SilentlyContinue
    }
}
