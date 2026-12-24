param(
    [int]$StartPort = 8086,
    [int]$PortStep = 10,
    [int]$CheckIntervalSeconds = 3,
    [int]$FailureThreshold = 3,
    [int]$StartupGraceSeconds = 30,
    [int]$MaxInstances = 5,
    [string]$EurekaHost = "",
    [string]$InstanceIp = ""
)

$ErrorActionPreference = "Stop"
$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
Set-Location $scriptDir

if ($EurekaHost) { $env:EUREKA_HOST = $EurekaHost }
if ($InstanceIp) { $env:INSTANCE_IP = $InstanceIp }

$jarPath = Join-Path $scriptDir "target\Order-0.0.1-SNAPSHOT.jar"
if (-not (Test-Path $jarPath)) {
    Write-Host "[WATCHDOG] Packaging Order microservice JAR first..." -ForegroundColor Cyan
    & .\mvnw.cmd -DskipTests package
    if ($LASTEXITCODE -ne 0 -or -not (Test-Path $jarPath)) {
        throw "Failed to build $jarPath"
    }
}

$logDir = Join-Path $scriptDir "logs"
New-Item -ItemType Directory -Force -Path $logDir | Out-Null

function Test-PortInUse {
    param([int]$Port)
    $listener = $null
    try {
        $listener = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, $Port)
        $listener.Start()
        return $false
    } catch {
        return $true
    } finally {
        if ($listener) { $listener.Stop() }
    }
}

function Get-NextFreePort {
    param([int]$CandidatePort, [int]$Step)
    $port = $CandidatePort
    while (Test-PortInUse -Port $port) {
        Write-Host "[WATCHDOG] Port $port is already in use, trying $($port + $Step)..." -ForegroundColor Yellow
        $port += $Step
    }
    return $port
}

function Test-OrderHealth {
    param([int]$Port)
    try {
        $resp = Invoke-RestMethod -Uri "http://localhost:$Port/actuator/health" -TimeoutSec 2
        return ($resp.status -eq "UP")
    } catch {
        return $false
    }
}

function Start-OrderInstance {
    param([int]$Port)
    $outLog = Join-Path $logDir "order-$Port.out.log"
    $errLog = Join-Path $logDir "order-$Port.err.log"

    Write-Host ""
    Write-Host "==========================================================" -ForegroundColor Green
    Write-Host "[WATCHDOG] Launching ORDER instance on port $Port..." -ForegroundColor Green
    Write-Host "  Swagger  : http://localhost:$Port/swagger-ui.html"
    Write-Host "  Health   : http://localhost:$Port/actuator/health"
    Write-Host "  Logs     : $outLog"
    Write-Host "==========================================================" -ForegroundColor Green

    $proc = Start-Process -FilePath "java" `
        -ArgumentList "-jar", "`"$jarPath`"", "--server.port=$Port" `
        -WorkingDirectory $scriptDir `
        -RedirectStandardOutput $outLog `
        -RedirectStandardError $errLog `
        -PassThru `
        -WindowStyle Hidden

    Write-Host "[WATCHDOG] Started PID $($proc.Id) on port $Port. Waiting up to ${StartupGraceSeconds}s for health UP..." -ForegroundColor Cyan

    $healthy = $false
    for ($i = 0; $i -lt $StartupGraceSeconds; $i++) {
        if ($proc.HasExited) {
            Write-Host "[WATCHDOG] PID $($proc.Id) on port $Port exited prematurely with code $($proc.ExitCode)." -ForegroundColor Red
            break
        }
        if (Test-OrderHealth -Port $Port) {
            $healthy = $true
            break
        }
        Start-Sleep -Seconds 1
    }

    if ($healthy) {
        Write-Host "[WATCHDOG] ORDER on port $Port (PID $($proc.Id)) is UP and healthy!" -ForegroundColor Green
    } else {
        Write-Host "[WATCHDOG] ORDER on port $Port did not report UP within ${StartupGraceSeconds}s." -ForegroundColor Yellow
    }

    return [PSCustomObject]@{
        Port      = $Port
        Process   = $proc
        StartedAt = Get-Date
    }
}

$spawned = @()
$nextPort = Get-NextFreePort -CandidatePort $StartPort -Step $PortStep
$current = Start-OrderInstance -Port $nextPort
$spawned += $current
$consecutiveFailures = 0

Write-Host "[WATCHDOG] Monitoring active ORDER instance on port $($current.Port) every ${CheckIntervalSeconds}s (Ctrl+C to stop watchdog)..." -ForegroundColor Cyan

while ($true) {
    Start-Sleep -Seconds $CheckIntervalSeconds

    $procDown = $current.Process.HasExited
    $healthOk = if ($procDown) { $false } else { Test-OrderHealth -Port $current.Port }

    if ($healthOk) {
        $consecutiveFailures = 0
        continue
    }

    if ($procDown) {
        Write-Host "[WATCHDOG] ALERT: ORDER on port $($current.Port) (PID $($current.Process.Id)) has STOPPED / CRASHED!" -ForegroundColor Red
        $triggerFailover = $true
    } else {
        $consecutiveFailures++
        Write-Host "[WATCHDOG] WARNING: Health check failed on port $($current.Port) ($consecutiveFailures/$FailureThreshold)" -ForegroundColor Yellow
        $triggerFailover = ($consecutiveFailures -ge $FailureThreshold)
    }

    if ($triggerFailover) {
        if ($spawned.Count -ge $MaxInstances) {
            Write-Host "[WATCHDOG] Reached MaxInstances ($MaxInstances). Stopping automatic failover." -ForegroundColor Red
            break
        }

        Write-Host "[WATCHDOG] Keeping previous instance on port $($current.Port) untouched (not removed)." -ForegroundColor Yellow
        $nextPort = Get-NextFreePort -CandidatePort ($current.Port + $PortStep) -Step $PortStep
        $current = Start-OrderInstance -Port $nextPort
        $spawned += $current
        $consecutiveFailures = 0
    }
}
