param(
    [string]$SourceJar = "C:\Users\Weatcen\Downloads\FiskHeroes-1.7.10-2.4.0.jar",
    [string]$ProjectRoot = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.IO.Compression.FileSystem

if (-not (Test-Path $SourceJar)) {
    throw "Source JAR not found: $SourceJar"
}

$resourcesDir = Join-Path $ProjectRoot "src\main\resources"
New-Item -ItemType Directory -Force -Path $resourcesDir | Out-Null

$zip = [System.IO.Compression.ZipFile]::OpenRead($SourceJar)

function Save-Entry($entry, [string]$relativeTarget) {
    $dest = Join-Path $resourcesDir ($relativeTarget -replace '/', '\')
    $parent = Split-Path -Parent $dest
    if (-not (Test-Path $parent)) {
        New-Item -ItemType Directory -Force -Path $parent | Out-Null
    }
    $inStream = $entry.Open()
    $outStream = [System.IO.File]::Create($dest)
    try {
        $inStream.CopyTo($outStream)
    } finally {
        $outStream.Close()
        $inStream.Close()
    }
}

$heroFiles = New-Object System.Collections.Generic.List[string]
$externalHeroFiles = New-Object System.Collections.Generic.List[string]
$powerFiles = New-Object System.Collections.Generic.List[string]
$augmentFiles = New-Object System.Collections.Generic.List[string]
$fabricatorFiles = New-Object System.Collections.Generic.List[string]
$heroTextures = New-Object System.Collections.Generic.List[string]

$extractedCount = 0

foreach ($entry in $zip.Entries) {
    if ($entry.FullName.EndsWith('/')) { continue }
    $fn = $entry.FullName

    $shouldExtract = $false
    if ($fn -eq "heropack.json" -or $fn -eq "fiskheroes-banner.png") {
        $shouldExtract = $true
    }
    elseif ($fn -like "assets/fiskheroes/data/heroes/*.js") {
        $shouldExtract = $true
        if ($fn -like "assets/fiskheroes/data/heroes/external/*.js") {
            $externalHeroFiles.Add($fn)
        } else {
            $heroFiles.Add($fn)
        }
    }
    elseif ($fn -like "assets/fiskheroes/data/powers/*.json") {
        $shouldExtract = $true
        $powerFiles.Add($fn)
    }
    elseif ($fn -like "assets/fiskheroes/data/augments/*.json") {
        $shouldExtract = $true
        $augmentFiles.Add($fn)
    }
    elseif ($fn -like "assets/fiskheroes/data/fabricator/*.json" -or $fn -like "assets/fiskheroes/data/fabricator/*/*.json") {
        $shouldExtract = $true
        if ($fn -like "assets/fiskheroes/data/fabricator/nodes/*.json") {
            $fabricatorFiles.Add($fn)
        }
    }
    elseif ($fn -like "assets/fiskheroes/textures/heroes/*.png" -or $fn -like "assets/fiskheroes/textures/heroes/*/*.png") {
        $shouldExtract = $true
        $heroTextures.Add($fn)
    }
    elseif ($fn -like "assets/fiskheroes/textures/items/heroes/*.png" -or
            $fn -eq "assets/fiskheroes/textures/items/suit_core.png" -or
            $fn -like "assets/fiskheroes/textures/items/chestpiece_base*.png") {
        $shouldExtract = $true
    }

    if ($shouldExtract) {
        Save-Entry $entry $fn
        $extractedCount++
    }
}

# Convert en_US.lang to modern en_us.json
$langEntry = $zip.GetEntry("assets/fiskheroes/lang/en_US.lang")
if ($null -eq $langEntry) {
    throw "Could not find assets/fiskheroes/lang/en_US.lang in $SourceJar"
}

$sr = New-Object System.IO.StreamReader($langEntry.Open(), [System.Text.Encoding]::UTF8)
$langContent = $sr.ReadToEnd()
$sr.Close()

$langMap = [ordered]@{}
foreach ($rawLine in ($langContent -split "`r?`n")) {
    $line = $rawLine.Trim()
    if ([string]::IsNullOrWhiteSpace($line) -or $line.StartsWith("#") -or $line.StartsWith("//")) {
        continue
    }
    $eqIdx = $line.IndexOf('=')
    if ($eqIdx -gt 0) {
        $key = $line.Substring(0, $eqIdx).Trim()
        $val = $line.Substring($eqIdx + 1)
        if (-not $langMap.Contains($key)) {
            $langMap[$key] = $val
        }
    }
}

# Add 1.20.1 Core Item, Creative Tab, Keybind & Command localization keys
$extraKeys = [ordered]@{
    "itemGroup.fiskheroes" = "Fisk's Superheroes"
    "item.fiskheroes.superhero_helmet" = "Superhero Helmet"
    "item.fiskheroes.superhero_chestplate" = "Superhero Chestplate"
    "item.fiskheroes.superhero_leggings" = "Superhero Leggings"
    "item.fiskheroes.superhero_boots" = "Superhero Boots"
    "key.categories.fiskheroes" = "Fisk's Superheroes"
    "key.fiskheroes.ability_1" = "Ability 1"
    "key.fiskheroes.ability_2" = "Ability 2"
    "key.fiskheroes.ability_3" = "Ability 3"
    "key.fiskheroes.ability_4" = "Ability 4"
    "key.fiskheroes.ability_5" = "Ability 5"
    "key.fiskheroes.mask_toggle" = "Toggle Mask / Transform"
    "key.fiskheroes.speed_up" = "Increase Speed Level"
    "key.fiskheroes.speed_down" = "Decrease Speed Level"
    "tooltip.fiskheroes.tier" = "Tier %s"
    "tooltip.fiskheroes.powers" = "Powers:"
}
foreach ($k in $extraKeys.Keys) {
    $langMap[$k] = $extraKeys[$k]
}

$langOutPath = Join-Path $resourcesDir "assets\fiskheroes\lang\en_us.json"
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $langOutPath) | Out-Null
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)
$langJson = $langMap | ConvertTo-Json -Depth 4
[System.IO.File]::WriteAllText($langOutPath, $langJson, $utf8NoBom)

# Write heropack_index.json for reliable classpath loading
$heroFiles.Sort()
$externalHeroFiles.Sort()
$powerFiles.Sort()
$augmentFiles.Sort()
$fabricatorFiles.Sort()
$heroTextures.Sort()

$indexObj = [ordered]@{
    heroes = @($heroFiles)
    externalHeroes = @($externalHeroFiles)
    powers = @($powerFiles)
    augments = @($augmentFiles)
    fabricatorNodes = @($fabricatorFiles)
    heroTextures = @($heroTextures)
}
$indexOutPath = Join-Path $resourcesDir "assets\fiskheroes\data\heropack_index.json"
New-Item -ItemType Directory -Force -Path (Split-Path -Parent $indexOutPath) | Out-Null
[System.IO.File]::WriteAllText($indexOutPath, ($indexObj | ConvertTo-Json -Depth 4), $utf8NoBom)

# Generate 1.20.1 item model JSONs for superhero armor pieces
$itemModelsDir = Join-Path $resourcesDir "assets\fiskheroes\models\item"
New-Item -ItemType Directory -Force -Path $itemModelsDir | Out-Null

$armorModels = @{
    "superhero_helmet" = "fiskheroes:item/heroes/superhero_helmet"
    "superhero_chestplate" = "fiskheroes:item/heroes/superhero_chestplate"
    "superhero_leggings" = "fiskheroes:item/chestpiece_base"
    "superhero_boots" = "fiskheroes:item/suit_core"
}
foreach ($m in $armorModels.GetEnumerator()) {
    $modelObj = [ordered]@{
        parent = "minecraft:item/generated"
        textures = [ordered]@{
            layer0 = $m.Value
        }
    }
    $mPath = Join-Path $itemModelsDir "$($m.Key).json"
    [System.IO.File]::WriteAllText($mPath, ($modelObj | ConvertTo-Json -Depth 4), $utf8NoBom)
}

$zip.Dispose()

Write-Output "Extracted $extractedCount files."
Write-Output "Heroes: $($heroFiles.Count), External JS: $($externalHeroFiles.Count), Powers: $($powerFiles.Count), Augments: $($augmentFiles.Count), Fabricator Nodes: $($fabricatorFiles.Count)"
Write-Output "Lang keys: $($langMap.Count)"
