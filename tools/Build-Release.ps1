# Build from the integration checkout. Report other agents' pending work without merging it.
$ErrorActionPreference = 'Stop'
Push-Location (Split-Path -Parent $PSScriptRoot)
try {
    if ((git branch --show-current) -ne 'main') { throw 'Run the release build from main.' }
    $pending = @(git branch --no-merged HEAD --format='%(refname:short)')
    if ($LASTEXITCODE) { throw 'Could not inspect branches.' }
    foreach ($branch in $pending) { Write-Warning "Unmerged branch excluded from release - $branch" }
    $root = git rev-parse --show-toplevel
    foreach ($line in git worktree list --porcelain) {
        if (!$line.StartsWith('worktree ')) { continue }
        $dir = $line.Substring(9)
        $changes = git -C $dir status --porcelain -- src gradle.properties build.gradle
        if ($LASTEXITCODE) { throw "Cannot inspect $dir" }
        if ($changes -and $dir -ne $root) { Write-Warning "Uncommitted work excluded from release - $dir" }
        if ($changes -and $dir -eq $root) { Write-Warning 'Local edits on main will be included.' }
    }
    $version = (ConvertFrom-StringData (Get-Content gradle.properties -Raw)).mod_version
    $jar = Join-Path $PWD "build/libs/pinnacleofpower-$version.jar"
    & .\gradlew.bat build
    if ($LASTEXITCODE) { throw 'Build failed.' }
    Add-Type -AssemblyName System.IO.Compression.FileSystem
    $zip = [IO.Compression.ZipFile]::OpenRead($jar)
    try {
        $entries = $zip.Entries.FullName
        foreach ($source in Get-ChildItem src/main/java/com/pinnacle/pop/power/impl -Filter '*.java') {
            $entry = "com/pinnacle/pop/power/impl/$($source.BaseName).class"
            if ($entries -notcontains $entry) { throw "Missing $entry" }
        }
        if ($entries -match '/(InventoryCheck|SaberPreview|.*Tests)\.class$') { throw 'Test code in release.' }
    } finally { $zip.Dispose() }
    Get-FileHash -LiteralPath $jar
} finally { Pop-Location }
