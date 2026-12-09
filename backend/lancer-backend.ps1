# Lance le back-end Banque IA.
# Les secrets (cle Gemini, mot de passe PostgreSQL) sont demandes en saisie masquee
# et ne vivent que dans la memoire de cette fenetre : ils ne sont ecrits dans aucun fichier.
# Usage (PowerShell, dans le dossier backend) :  powershell -ExecutionPolicy Bypass -File .\lancer-backend.ps1
# Option -Reinitialiser : vide la base banque_ia (donnees fictives) pour recreer les donnees de demo au demarrage.

param([switch]$Reinitialiser)

function Read-Secret([string]$invite) {
    $s = Read-Host -Prompt $invite -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($s)
    try { [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr) }
    finally { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr) }
}

if (-not $env:DB_PASSWORD)    { $env:DB_PASSWORD    = Read-Secret "Mot de passe PostgreSQL (utilisateur postgres)" }
if (-not $env:GEMINI_API_KEY) { $env:GEMINI_API_KEY = Read-Secret "Cle API Gemini (Entree pour lancer sans IA)" }

# Maven : celui du PATH, sinon celui fourni avec IntelliJ IDEA.
$mvn = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (-not $mvn) {
    $mvn = Get-ChildItem 'C:\Program Files\JetBrains\IntelliJ IDEA*\plugins\maven-plugin\lib\maven3\bin\mvn.cmd' -ErrorAction SilentlyContinue |
           Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
}
if (-not $mvn) { Write-Error "Maven introuvable : installez-le ou ouvrez le projet dans IntelliJ."; exit 1 }

if ($Reinitialiser) {
    $psql = Get-ChildItem 'C:\Program Files\PostgreSQL\*\bin\psql.exe' -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending | Select-Object -First 1 -ExpandProperty FullName
    if (-not $psql) { Write-Error "psql introuvable (PostgreSQL)."; exit 1 }
    $env:PGPASSWORD = $env:DB_PASSWORD
    & $psql -h localhost -U postgres -d banque_ia -w -v ON_ERROR_STOP=1 -c "DROP SCHEMA public CASCADE; CREATE SCHEMA public;"
    Remove-Item Env:PGPASSWORD
    if ($LASTEXITCODE -ne 0) { Write-Error "Reinitialisation impossible (mot de passe ?)."; exit 1 }
    Write-Host "Base banque_ia videe : les donnees de demo seront recreees." -ForegroundColor Green
}

Set-Location $PSScriptRoot
& $mvn -B spring-boot:run
