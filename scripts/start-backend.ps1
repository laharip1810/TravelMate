<#  Starts the Spring Boot API on http://localhost:8080 (reads ..\.env automatically). #>
$root = Split-Path -Parent $PSScriptRoot
Set-Location (Join-Path $root 'backend')
.\mvnw.cmd spring-boot:run
