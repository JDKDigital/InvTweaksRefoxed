param([int]$TimeoutMinutes = 20, [switch]$ClientOnly)

Set-Location $PSScriptRoot

if ($ClientOnly) {
    $serverDir = Join-Path $PSScriptRoot 'run-testserver-clientonly'
    $serverTask = 'runTestServerClientOnly'
    $botTask = 'runBotClientOnly'
    $port = 25598
} else {
    $serverDir = Join-Path $PSScriptRoot 'run-testserver'
    $serverTask = 'runTestServer'
    $botTask = 'runBotClient'
    $port = 25599
}
$botDir = Join-Path $PSScriptRoot 'run-bot'
$results = Join-Path $serverDir 'ittest-results.txt'
$log = Join-Path $serverDir 'logs\latest.log'
if (Test-Path $results) { Remove-Item $results }
New-Item -ItemType Directory -Force $serverDir, $botDir, (Join-Path $botDir 'config') | Out-Null

Set-Content -Encoding ascii (Join-Path $serverDir 'eula.txt') 'eula=true'
Set-Content -Encoding ascii (Join-Path $serverDir 'ops.json') '[]'
Set-Content -Encoding ascii (Join-Path $serverDir 'server.properties') @"
online-mode=false
server-port=$port
pause-when-empty-seconds=0
level-type=minecraft\:flat
generate-structures=false
spawn-protection=0
difficulty=peaceful
spawn-monsters=false
spawn-animals=false
"@

Set-Content -Encoding ascii (Join-Path $botDir 'options.txt') @"
onboardAccessibility:false
skipMultiplayerWarning:true
joinedFirstServer:true
soundCategory_master:0.0
pauseOnLostFocus:false
tutorialStep:none
"@

$fml = Join-Path $botDir 'config\fml.toml'
if (Test-Path $fml) {
    $content = Get-Content $fml -Raw
    if ($content -match 'earlyWindowControl') {
        $content = $content -replace 'earlyWindowControl\s*=\s*\w+', 'earlyWindowControl = false'
    } else {
        $content = $content + "`nearlyWindowControl = false`n"
    }
    Set-Content -Encoding ascii $fml $content
} else {
    Set-Content -Encoding ascii $fml 'earlyWindowControl = false'
}

function Stop-Runs {
    Get-CimInstance Win32_Process -Filter "Name like '%java%'" |
        Where-Object { $_.CommandLine -match 'testServer\w*RunProgramArgs|botClient\w*RunProgramArgs' } |
        ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue }
}

Stop-Runs
$started = Get-Date
$deadline = $started.AddMinutes($TimeoutMinutes)

$server = Start-Process -FilePath .\gradlew.bat -ArgumentList $serverTask -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput (Join-Path $serverDir 'gradle.out') -RedirectStandardError (Join-Path $serverDir 'gradle.err')
while ($true) {
    Start-Sleep -Seconds 3
    if ($server.HasExited) { Write-Output "The test server exited before it finished starting; see $log"; exit 3 }
    if ((Get-Date) -gt $deadline) { Stop-Runs; Write-Output 'The test server did not start in time'; exit 3 }
    if ((Test-Path $log) -and (Get-Item $log).LastWriteTime -gt $started -and (Select-String -Path $log -Pattern 'Done \(' -Quiet)) { break }
}

$client = Start-Process -FilePath .\gradlew.bat -ArgumentList $botTask -PassThru -WindowStyle Hidden `
    -RedirectStandardOutput (Join-Path $botDir 'gradle.out') -RedirectStandardError (Join-Path $botDir 'gradle.err')
$timedOut = $false
$clientExitedAt = $null
while (-not ($client.HasExited -and $server.HasExited)) {
    Start-Sleep -Seconds 5
    if ($client.HasExited -and -not $clientExitedAt) { $clientExitedAt = Get-Date }
    $late = $clientExitedAt -and -not $server.HasExited -and (Get-Date) -gt $clientExitedAt.AddMinutes(2)
    if ((Get-Date) -gt $deadline -or $late) {
        $timedOut = -not $late
        Stop-Runs
        $client.WaitForExit(60000) | Out-Null
        $server.WaitForExit(60000) | Out-Null
        break
    }
}
Stop-Runs

if (-not (Test-Path $results)) { Write-Output "No scenario finished; see $log and $botDir\logs\latest.log"; exit 2 }
Get-Content $results
if (-not (Select-String -Path $results -Pattern '^ITTEST SUMMARY' -Quiet)) {
    $reason = if ($timedOut) { "the run passed the $TimeoutMinutes minute limit" } else { 'the bot stopped early' }
    Write-Output "INCOMPLETE: $reason; see $log and $botDir\logs\latest.log"
    exit 2
}
if (Select-String -Path $results -Pattern '^FAIL ' -Quiet) { exit 1 }
exit 0
