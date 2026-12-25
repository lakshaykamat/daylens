$ErrorActionPreference = 'Stop'
if ($PSVersionTable.PSEdition -eq 'Core') {
    & powershell.exe -NoProfile -ExecutionPolicy Bypass -File $PSCommandPath
    exit $LASTEXITCODE
}
Add-Type -AssemblyName System.Drawing

Add-Type -ReferencedAssemblies System.Drawing -TypeDefinition @'
using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;

public static class DaylensLogoAssets {
    static Bitmap Resize(Bitmap source, int width, int height) {
        var result = new Bitmap(width, height, PixelFormat.Format32bppArgb);
        using (var g = Graphics.FromImage(result)) {
            g.CompositingMode = CompositingMode.SourceCopy;
            g.InterpolationMode = InterpolationMode.HighQualityBicubic;
            g.PixelOffsetMode = PixelOffsetMode.HighQuality;
            g.DrawImage(source, new Rectangle(0, 0, width, height));
        }
        return result;
    }

    public static Bitmap Extract(string path, bool night, bool mono) {
        using (var source = new Bitmap(path))
        using (var crop = new Bitmap(1088, 1088, PixelFormat.Format32bppArgb)) {
            using (var g = Graphics.FromImage(crop)) {
                g.DrawImage(source, new Rectangle(0, 0, 1088, 1088),
                    new Rectangle(480, 480, 1088, 1088), GraphicsUnit.Pixel);
            }
            var rect = new Rectangle(0, 0, crop.Width, crop.Height);
            var data = crop.LockBits(rect, ImageLockMode.ReadWrite, PixelFormat.Format32bppArgb);
            try {
                var pixels = new byte[data.Stride * data.Height];
                Marshal.Copy(data.Scan0, pixels, 0, pixels.Length);
                for (int i = 0; i < pixels.Length; i += 4) {
                    int b = pixels[i], g = pixels[i + 1], r = pixels[i + 2];
                    bool green = g > r && g > b;
                    bool purple = b > g && r > g;
                    float alpha = green ? (g - r - 1) / 22f : purple ? (b - g - 1) / 20f : 0f;
                    alpha = Math.Min(1f, Math.Max(0f, alpha));
                    if (alpha < .12f) alpha = 0f;
                    Color ink = mono ? Color.White : green
                        ? (night ? Color.FromArgb(164, 200, 172) : Color.FromArgb(75, 107, 84))
                        : (night ? Color.FromArgb(196, 175, 216) : Color.FromArgb(138, 123, 152));
                    pixels[i] = ink.B; pixels[i + 1] = ink.G; pixels[i + 2] = ink.R;
                    pixels[i + 3] = (byte)(alpha * 255);
                }
                var mask = (byte[])pixels.Clone();
                for (int y = 1; y < data.Height - 1; y++) {
                    for (int x = 1; x < data.Width - 1; x++) {
                        int i = y * data.Stride + x * 4 + 3;
                        if (mask[i] == 0 || mask[i] == 255) continue;
                        int neighbors = 0;
                        for (int dy = -1; dy <= 1; dy++)
                            for (int dx = -1; dx <= 1; dx++)
                                if (mask[i + dy * data.Stride + dx * 4] > 100) neighbors++;
                        if (neighbors < 4) pixels[i] = 0;
                        else if (mask[i] > 210) pixels[i] = 255;
                    }
                }
                Marshal.Copy(pixels, 0, data.Scan0, pixels.Length);
            } finally { crop.UnlockBits(data); }
            return Resize(crop, 512, 512);
        }
    }

    public static void Adaptive(Bitmap logo, string path) {
        using (var result = new Bitmap(432, 432, PixelFormat.Format32bppArgb))
        using (var g = Graphics.FromImage(result))
        using (var small = Resize(logo, 264, 264)) {
            g.DrawImage(small, 84, 84);
            result.Save(path, ImageFormat.Png);
        }
    }

    public static void Legacy(Bitmap logo, string path, int size, bool round) {
        using (var result = new Bitmap(size, size, PixelFormat.Format32bppArgb))
        using (var g = Graphics.FromImage(result))
        using (var shape = new GraphicsPath())
        using (var small = Resize(logo, (int)(size * .72f), (int)(size * .72f))) {
            g.SmoothingMode = SmoothingMode.AntiAlias;
            int d = size / 2;
            if (round) shape.AddEllipse(0, 0, size, size);
            else {
                int arc = (int)(size * .4f);
                shape.AddArc(0, 0, arc, arc, 180, 90);
                shape.AddArc(size - arc, 0, arc, arc, 270, 90);
                shape.AddArc(size - arc, size - arc, arc, arc, 0, 90);
                shape.AddArc(0, size - arc, arc, arc, 90, 90);
                shape.CloseFigure();
            }
            using (var brush = new SolidBrush(Color.FromArgb(248, 244, 235))) g.FillPath(brush, shape);
            g.DrawImage(small, (size - small.Width) / 2, (size - small.Height) / 2);
            result.Save(path, ImageFormat.Png);
        }
    }
}
'@

$res = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../app/src/main/res'))
$source = Join-Path $PSScriptRoot 'daylens-logo-source.png'
foreach ($dir in @('drawable-nodpi')) {
    New-Item -ItemType Directory -Force (Join-Path $res $dir) | Out-Null
}
$logo = [DaylensLogoAssets]::Extract($source, $false, $false)
$night = [DaylensLogoAssets]::Extract($source, $true, $false)
$mono = [DaylensLogoAssets]::Extract($source, $false, $true)
try {
    $logo.Save((Join-Path $res 'drawable-nodpi/daylens_logo.png'), [Drawing.Imaging.ImageFormat]::Png)
    $night.Save((Join-Path $res 'drawable-nodpi/daylens_logo_dark.png'), [Drawing.Imaging.ImageFormat]::Png)
    [DaylensLogoAssets]::Adaptive($logo, (Join-Path $res 'drawable-nodpi/daylens_launcher_mark.png'))
    [DaylensLogoAssets]::Adaptive($mono, (Join-Path $res 'drawable-nodpi/daylens_launcher_mono.png'))
    $sizes = @{ mdpi = 48; hdpi = 72; xhdpi = 96; xxhdpi = 144; xxxhdpi = 192 }
    foreach ($density in $sizes.Keys) {
        $dir = Join-Path $res "mipmap-$density"
        [DaylensLogoAssets]::Legacy($logo, (Join-Path $dir 'ic_launcher.png'), $sizes[$density], $false)
        [DaylensLogoAssets]::Legacy($logo, (Join-Path $dir 'ic_launcher_round.png'), $sizes[$density], $true)
    }
} finally {
    $logo.Dispose()
    $night.Dispose()
    $mono.Dispose()
}
