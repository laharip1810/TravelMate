<#
  TravelMate one-time setup for Windows (PowerShell).
  Run from the project root:   powershell -ExecutionPolicy Bypass -File .\scripts\setup.ps1
#>
$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

function Test-Command($name) { return [bool](Get-Command $name -ErrorAction SilentlyContinue) }

Write-Host "`n== Checking prerequisites ==" -ForegroundColor Cyan
if (Test-Command java) { java -version } else { Write-Warning "Java not found. Install Java 17 or 21 (Temurin): winget install EclipseAdoptium.Temurin.17.JDK" }
if (Test-Command node) { Write-Host "Node $(node -v)" } else { Write-Warning "Node.js not found. Install Node 20 LTS: winget install OpenJS.NodeJS.LTS" }
if (Test-Command mvn) { Write-Host "Maven found" } else { Write-Host "Maven not on PATH - backend\mvnw.cmd will download it automatically." }
if (Test-Command psql) { psql --version } else { Write-Warning "psql not found. Install PostgreSQL 17: winget install PostgreSQL.PostgreSQL.17 (then add C:\Program Files\PostgreSQL\17\bin to PATH)" }

Write-Host "`n== Environment file ==" -ForegroundColor Cyan
if (-not (Test-Path .env)) { Copy-Item .env.example .env; Write-Host "Created .env from .env.example - edit it with your database password and optional API keys." }
else { Write-Host ".env already exists - leaving it unchanged." }
if (-not (Test-Path frontend\.env)) { Copy-Item frontend\.env.example frontend\.env; Write-Host "Created frontend\.env" }

Write-Host "`n== Installing frontend dependencies ==" -ForegroundColor Cyan
Push-Location frontend
npm install
Pop-Location

Write-Host "`nSetup complete. Next steps:" -ForegroundColor Green
Write-Host "  1. Create the database (once):   psql -U postgres -f database\create_database.sql"
Write-Host "  2. Start the API:                .\scripts\start-backend.ps1"
Write-Host "  3. Start the web app:            .\scripts\start-frontend.ps1   (then open http://localhost:5173)"
