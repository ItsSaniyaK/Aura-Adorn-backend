# =====================================================================
#  scripts/setup-local-db.ps1
# =====================================================================
#  Creates the earrings_db database and applies docs/schema.sql.
#
#  WHY A SCRIPT
#  The MySQL client on Windows is not on PATH by default, and the schema
#  file is at the repository root while you are standing in scripts\. Both
#  are easy to get subtly wrong. This removes both problems.
#
#  USAGE
#      powershell -ExecutionPolicy Bypass -File scripts\setup-local-db.ps1
#
#  It asks for your MySQL password. The password is handed to the client
#  through the MYSQL_PWD environment variable rather than on the command
#  line, because a `-pPASSWORD` argument is visible to every other process
#  on the machine while the command runs.
#
#  SAFE TO RUN TWICE. schema.sql uses CREATE TABLE IF NOT EXISTS and
#  ON DUPLICATE KEY UPDATE, so re-running it will not wipe your data or
#  duplicate the seed catalogue.
# =====================================================================

param(
    [string] $User      = 'root',
    [string] $Host_     = 'localhost',
    [int]    $Port      = 3306,
    [string] $DbName    = 'earrings_db',
    [string] $MysqlClient
)

$ErrorActionPreference = 'Stop'

$root   = Split-Path -Parent $PSScriptRoot
$schema = Join-Path $root 'docs\schema.sql'

if (-not (Test-Path -LiteralPath $schema)) {
    throw "Cannot find the schema file at: $schema"
}

# ---------------------------------------------------------------------
#  Locate mysql.exe
# ---------------------------------------------------------------------
# Usually NOT on PATH after a default MySQL install, so fall back to the
# standard install locations.
function Find-MysqlClient {
    if ($MysqlClient) {
        if (-not (Test-Path -LiteralPath $MysqlClient)) {
            throw "No mysql.exe at the -MysqlClient path: $MysqlClient"
        }
        return $MysqlClient
    }

    $onPath = Get-Command mysql.exe -ErrorAction SilentlyContinue
    if ($onPath) { return $onPath.Source }

    $found = Get-ChildItem -Path 'C:\Program Files\MySQL' -Filter 'mysql.exe' -Recurse `
                          -ErrorAction SilentlyContinue |
            Where-Object { $_.FullName -match '\\bin\\mysql\.exe$' } |
            Sort-Object FullName -Descending |
            Select-Object -First 1
    if ($found) { return $found.FullName }

    foreach ($alt in @('C:\xampp\mysql\bin\mysql.exe', 'C:\Program Files\MariaDB*\bin\mysql.exe')) {
        $hit = Get-Item $alt -ErrorAction SilentlyContinue | Select-Object -First 1
        if ($hit) { return $hit.FullName }
    }

    return $null
}

$mysql = Find-MysqlClient
if (-not $mysql) {
    throw @"
Could not find mysql.exe.

Looked on PATH and under C:\Program Files\MySQL. Either:
  - add the bin folder to PATH, or
  - pass the full path:
      .\setup-local-db.ps1 -MysqlClient 'C:\path\to\mysql.exe'
"@
}

$argsBase = @("-h$Host_", "-P$Port", "-u$User", '--batch', '--default-character-set=utf8mb4')

# ---------------------------------------------------------------------
#  Run the client without letting its stderr become a terminating error.
# ---------------------------------------------------------------------
# This is the subtle part, and getting it wrong means this script dies with
# a raw PowerShell stack trace instead of printing a usable message.
#
# In Windows PowerShell 5.1, `2>&1` on a native command merges the child's
# stderr into the PowerShell ERROR stream. Any text there -- which mysql
# writes for every normal diagnostic, including "Access denied" -- is then
# subject to $ErrorActionPreference. With 'Stop' the very first line makes
# the script throw, so the `if ($LASTEXITCODE -ne 0)` check below is never
# reached and the user never sees the explanation.
#
# So: relax the preference for the duration of the call, capture the real
# exit code, then restore it.
function Invoke-Mysql {
    param([string[]] $Arguments, [switch] $PassthruStdin)

    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try {
        $output = & $mysql @argsBase @Arguments 2>&1
        $code   = $LASTEXITCODE
    }
    finally {
        $ErrorActionPreference = $previous
    }

    return [pscustomobject]@{
        ExitCode = $code
        Output   = @($output | ForEach-Object { "$_" })
    }
}

Write-Host "Using client : $mysql"
Write-Host "Server      : $User@$Host_`:$Port"
Write-Host "Database    : $DbName"
Write-Host ''

# ---------------------------------------------------------------------
#  Password
# ---------------------------------------------------------------------
# Prompting keeps the secret out of shell history, which a typed argument
# would not.
if (-not $env:MYSQL_PWD) {
    $secure = Read-Host -Prompt 'MySQL password' -AsSecureString
    $ptr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secure)
    try {
        $env:MYSQL_PWD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($ptr)
    }
    finally {
        # Wipe the plaintext copy from unmanaged memory immediately.
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($ptr)
    }
}

# ---------------------------------------------------------------------
#  1. Reachable, and is the password right?
# ---------------------------------------------------------------------
Write-Host 'Checking connection...' -NoNewline
$probe = Invoke-Mysql -Arguments @('-e', 'SELECT VERSION();')

if ($probe.ExitCode -ne 0) {
    Write-Host 'FAILED'
    Write-Host ''
    $probe.Output | Select-Object -First 6 | ForEach-Object { Write-Host "  $_" }
    Write-Host ''
    Write-Host @"
Could not authenticate as '$User' on $Host_`:$Port.

  ERROR 1045 'Access denied' means the PASSWORD is wrong, not the host.
  The application.properties defaults are root/root.

  If you have forgotten the password, see the "Reset the MySQL root
  password" section of the README, or ask me and I will walk you through
  it.
"@
    Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
    exit 1
}

Write-Host "OK (server $($probe.Output | Select-Object -First 1))"
Write-Host ''

# ---------------------------------------------------------------------
#  2. Create the database
# ---------------------------------------------------------------------
# utf8mb4 is not optional: product names and descriptions are free text and
# 3-byte utf8 cannot store a 4-byte character such as an emoji. The engine
# is named explicitly so the result does not depend on the server default.
Write-Host 'Creating database (if absent)...'
$create = Invoke-Mysql -Arguments @('-e', @"
CREATE DATABASE IF NOT EXISTS ``$DbName``
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;
"@)

if ($create.ExitCode -ne 0) {
    $create.Output | Select-Object -First 6 | ForEach-Object { Write-Host "  $_" }
    throw "Could not create the database '$DbName'."
}
Write-Host "  $DbName is present."
Write-Host ''

# ---------------------------------------------------------------------
#  3. Apply the schema
# ---------------------------------------------------------------------
# mysql reads a script from STDIN; passing a path is not portable. UTF8 is
# forced because the seed data contains typographic punctuation.
Write-Host 'Applying docs/schema.sql...'
$previous = $ErrorActionPreference
$ErrorActionPreference = 'Continue'
try {
    $schemaText = Get-Content -LiteralPath $schema -Raw -Encoding UTF8
    $apply = $schemaText | & $mysql @argsBase $DbName 2>&1
    $applyCode = $LASTEXITCODE
}
finally {
    $ErrorActionPreference = $previous
}

if ($applyCode -ne 0) {
    @($apply) | Select-Object -First 8 | ForEach-Object { Write-Host "  $_" }
    Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue
    throw @"
schema.sql failed to apply.

If the message mentions an existing table or a duplicate key, the schema is
already partly there. That is safe: the file is written to be re-runnable.
Re-run this script.
"@
}

Write-Host '  applied.'
Write-Host ''

# ---------------------------------------------------------------------
#  4. Report what now exists, so success is visible rather than assumed
# ---------------------------------------------------------------------
$tables = Invoke-Mysql -Arguments @('-e', @"
SELECT TABLE_NAME, TABLE_ROWS FROM INFORMATION_SCHEMA.TABLES
 WHERE TABLE_SCHEMA='$DbName' ORDER BY TABLE_NAME;
"@)

if ($tables.ExitCode -eq 0) {
    Write-Host "Tables in ${DbName}:"
    foreach ($line in $tables.Output) {
        # Skip the header row mysql --batch prints.
        if ($line -match '^TABLE_NAME') { continue }
        Write-Host "  $line"
    }
    Write-Host ''
}

$counts = Invoke-Mysql -Arguments @('-e', "SELECT (SELECT COUNT(*) FROM $DbName.category) AS categories, (SELECT COUNT(*) FROM $DbName.product) AS products;")

if ($counts.ExitCode -eq 0) {
    Write-Host "Seed data: $($counts.Output | Select-Object -Last 1)   (categories, products)"
    Write-Host ''
}

Remove-Item Env:\MYSQL_PWD -ErrorAction SilentlyContinue

Write-Host '---------------------------------------------------------------------'
Write-Host ' Done.'
Write-Host ''
Write-Host ' Start the six services, one terminal each:'
Write-Host ''
Write-Host '   foreach ($s in ''user-service'',''auth-service'',''product-service'','
Write-Host '                     ''cart-service'',''order-service'',''payment-service'') {'
Write-Host '       cd $s; mvn spring-boot:run'
Write-Host '   }'
Write-Host ''
Write-Host ' Then the frontend, in another terminal:'
Write-Host ''
Write-Host '   cd frontend'
Write-Host '   npm install'
Write-Host '   npm run dev'
Write-Host ''
Write-Host ' Pay with the Razorpay TEST card 4111 1111 1111 1111, any future'
Write-Host ' expiry, any CVV.'
Write-Host ''
Write-Host '---------------------------------------------------------------------'