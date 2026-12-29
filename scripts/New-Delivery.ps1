param([string]$OutputDirectory = 'delivery')

$ErrorActionPreference = 'Stop'
$projectRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$outputPath = [IO.Path]::GetFullPath((Join-Path $projectRoot $OutputDirectory))
if (-not $outputPath.StartsWith($projectRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
    throw 'OutputDirectory must be inside the TaskFlow workspace.'
}
New-Item -ItemType Directory -Force -Path $outputPath | Out-Null
$archivePath = Join-Path $outputPath ('TaskFlow-source-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '.zip')
Add-Type -AssemblyName System.IO.Compression
Add-Type -AssemblyName System.IO.Compression.FileSystem
$stream = [IO.File]::Open($archivePath, [IO.FileMode]::CreateNew)
$archive = New-Object IO.Compression.ZipArchive($stream, [IO.Compression.ZipArchiveMode]::Create)
$fileCount = 0
function Add-SourceDirectory([string]$Directory, [string]$Prefix) {
    foreach ($item in Get-ChildItem -LiteralPath $Directory -Force) {
        if ($item.Attributes -band [IO.FileAttributes]::ReparsePoint) { continue }
        $entryName = if ($Prefix) { "$Prefix/$($item.Name)" } else { $item.Name }
        if ($item.PSIsContainer) {
            if ($item.Name -in @('node_modules','target','dist','unpackage','.git','.idea','.vscode','.hbuilderx','.tmp','delivery')) { continue }
            if ($item.FullName -eq $outputPath) { continue }
            Add-SourceDirectory $item.FullName $entryName
        } else {
            if ($item.Name -like '*.log' -or $item.Name -like '.env*' -or $item.Name -eq 'Thumbs.db') { continue }
            if ($entryName -match '^taskflow-server/config/' -and $item.Name -ne 'application.example.properties') { continue }
            [IO.Compression.ZipFileExtensions]::CreateEntryFromFile($archive, $item.FullName, $entryName, [IO.Compression.CompressionLevel]::Optimal) | Out-Null
            $script:fileCount++
        }
    }
}
try { Add-SourceDirectory $projectRoot '' }
finally { $archive.Dispose(); $stream.Dispose() }
$check = [IO.Compression.ZipFile]::OpenRead($archivePath)
try {
    $names = @($check.Entries | ForEach-Object { $_.FullName })
    if ($names -match '(^|/)(node_modules|target|dist|unpackage|\.git|delivery)/' -or $names -contains 'taskflow-server/config/application.properties') {
        throw 'Archive contains excluded generated output or local configuration.'
    }
    foreach ($required in @('README.md','taskflow-server/pom.xml','taskflow-app/package-lock.json','taskflow-app/pages.json','taskflow-app/manifest.json','sql/schema.sql','sql/data.sql')) {
        if ($names -notcontains $required) { throw "Missing delivery file: $required" }
    }
} finally { $check.Dispose() }
Get-Item -LiteralPath $archivePath | Select-Object FullName,Length
Write-Output "Verified $fileCount source and evidence files. Development dependencies and local config remain in the workspace."
