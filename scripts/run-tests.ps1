<#  Runs backend (JUnit) and frontend (Vitest) tests, then a production frontend build. #>
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Write-Host "== Backend tests ==" -ForegroundColor Cyan
Push-Location (Join-Path $root 'backend'); .\mvnw.cmd -B test; $b = $LASTEXITCODE; Pop-Location
Write-Host "== Frontend tests ==" -ForegroundColor Cyan
Push-Location (Join-Path $root 'frontend'); npm test; $f = $LASTEXITCODE
Write-Host "== Frontend build ==" -ForegroundColor Cyan
npm run build; $g = $LASTEXITCODE; Pop-Location
if ($b -ne 0 -or $f -ne 0 -or $g -ne 0) { Write-Error "Some steps failed (backend=$b, frontend tests=$f, build=$g)"; exit 1 }
Write-Host "All tests and the build passed." -ForegroundColor Green
