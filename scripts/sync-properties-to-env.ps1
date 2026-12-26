[CmdletBinding(SupportsShouldProcess = $true)]
param(
    [string]$PropertyFile,
    [string]$LocalPropertyFile,
    [string]$ProdPropertyFile,
    [string]$EnvFile,
    [switch]$FillEmpty,
    [switch]$Overwrite
)

$repoRoot = Split-Path -Parent $PSScriptRoot
$resourceDir = Join-Path $repoRoot 'backend\krikbuzz-live\src\main\resources'
if (-not $PropertyFile) { $PropertyFile = Join-Path $resourceDir 'application.properties' }
if (-not $LocalPropertyFile) { $LocalPropertyFile = Join-Path $resourceDir 'application-local.properties' }
if (-not $ProdPropertyFile) { $ProdPropertyFile = Join-Path $resourceDir 'application-prod.properties' }
if (-not $EnvFile) { $EnvFile = Join-Path $repoRoot '.env' }

function Read-Properties([string]$Path) {
    if (-not (Test-Path -LiteralPath $Path -PathType Leaf)) {
        throw "Properties file not found: $Path"
    }

    $properties = [ordered]@{}
    $placeholderPattern = '\$\{(?<name>[A-Za-z_][A-Za-z0-9_]*)(?::(?<default>[^}]*))?\}'
    foreach ($line in [System.IO.File]::ReadAllLines($Path)) {
        if ($line -match '^\s*[#!]' -or $line -match '^\s*$') { continue }
        if ($line -notmatch '^\s*(?<key>[^:=\s]+)\s*(?:=|:)\s*(?<value>.*)$') { continue }

        $key = $Matches['key']
        if ($key -ceq 'spring.profiles.active') { continue }

        $value = $Matches['value']
        $placeholders = [regex]::Matches($value, $placeholderPattern)
        $environmentName = $null
        if ($placeholders.Count -gt 0) {
            $environmentName = $placeholders[0].Groups['name'].Value
            foreach ($placeholder in $placeholders) {
                $replacement = ''
                if ($placeholder.Groups['default'].Success) {
                    $replacement = $placeholder.Groups['default'].Value
                }
                $value = $value.Replace($placeholder.Value, $replacement)
            }
        }

        $properties[$key] = [pscustomobject]@{
            EnvironmentName = $environmentName
            Value           = $value
        }
    }

    return [pscustomobject]@{ Items = $properties }
}

$properties = [ordered]@{}
foreach ($path in @($PropertyFile, $LocalPropertyFile)) {
    $parsed = (Read-Properties $path).Items
    foreach ($key in $parsed.Keys) { $properties[$key] = $parsed[$key] }
}

$prodAliases = @{}
$prodProperties = (Read-Properties $ProdPropertyFile).Items
foreach ($key in $prodProperties.Keys) {
    if ($prodProperties[$key].EnvironmentName) {
        $prodAliases[$key] = $prodProperties[$key].EnvironmentName
    }
}

$generated = [ordered]@{}
foreach ($key in $properties.Keys) {
    $entry = $properties[$key]
    if ($prodAliases.ContainsKey($key)) {
        $environmentName = $prodAliases[$key]
    } elseif ($entry.EnvironmentName) {
        $environmentName = $entry.EnvironmentName
    } else {
        $environmentName = ($key -replace '-', '' -replace '\.', '_' -replace '[^A-Za-z0-9_]', '_').ToUpperInvariant()
    }
    $generated[$environmentName] = $entry.Value
}

$envLines = [System.Collections.Generic.List[string]]::new()
if (Test-Path -LiteralPath $EnvFile -PathType Leaf) {
    foreach ($line in [System.IO.File]::ReadAllLines($EnvFile)) { $envLines.Add($line) }
}

$lineIndexes = @{}
for ($index = 0; $index -lt $envLines.Count; $index++) {
    if ($envLines[$index] -match '^\s*(?:export\s+)?(?<name>[A-Za-z_][A-Za-z0-9_]*)\s*=') {
        $lineIndexes[$Matches['name']] = $index
    }
}

$changedNames = [System.Collections.Generic.List[string]]::new()
foreach ($name in $generated.Keys) {
    $value = [string]$generated[$name]
    $escapedValue = $value.Replace("'", "\'")
    $newLine = "$name='$escapedValue'"

    if ($lineIndexes.ContainsKey($name)) {
        $index = $lineIndexes[$name]
        $existingValue = ($envLines[$index] -split '=', 2)[1].Trim()
        $isEmpty = [string]::IsNullOrWhiteSpace($existingValue) -or $existingValue -eq "''" -or $existingValue -eq '""'
        if ($Overwrite -or ($FillEmpty -and $isEmpty)) {
            $envLines[$index] = $newLine
            $changedNames.Add($name)
        }
    } else {
        $lineIndexes[$name] = $envLines.Count
        $envLines.Add($newLine)
        $changedNames.Add($name)
    }
}

if ($changedNames.Count -eq 0) {
    Write-Output 'No environment variables needed changes.'
    return
}

if ($PSCmdlet.ShouldProcess($EnvFile, "Update $($changedNames.Count) environment variables")) {
    $encoding = New-Object System.Text.UTF8Encoding -ArgumentList $false
    [System.IO.File]::WriteAllLines($EnvFile, $envLines.ToArray(), $encoding)
    Write-Output "Updated $($changedNames.Count) environment variables: $($changedNames -join ', ')"
} else {
    Write-Output "Would update $($changedNames.Count) environment variables: $($changedNames -join ', ')"
}
