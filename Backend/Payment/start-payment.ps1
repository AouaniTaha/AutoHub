$ErrorActionPreference = 'Stop'

$paymentDir = $PSScriptRoot
$mavenWrapper = Join-Path $paymentDir 'mvnw.cmd'

if (-not (Test-Path -LiteralPath $mavenWrapper)) {
    throw "Maven wrapper not found: $mavenWrapper"
}

Start-Process -FilePath $env:ComSpec `
    -ArgumentList @('/c', 'mvnw.cmd spring-boot:run') `
    -WorkingDirectory $paymentDir

Start-Process -FilePath $env:ComSpec `
    -ArgumentList @('/c', 'mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=instance-2"') `
    -WorkingDirectory $paymentDir

Write-Host 'Payment instances launched on ports 8087 and 8088.'
