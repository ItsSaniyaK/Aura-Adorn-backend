# =====================================================================
#  Copies the shared security classes (JWT service, JWT filter, CSRF
#  cookie filter, authenticated-user record, auth-session repository,
#  CSRF token endpoint) from auth-service into every other service that
#  must honour the cookie, rewriting the package name for the target
#  service.
#
#  Each service keeps its own pom.xml as required, so these classes
#  live in each jar rather than in a shared library. They are byte-for-
#  byte identical apart from the `package` line, which keeps the token
#  format consistent across the platform.
#
#  WHY auth-service IS THE SOURCE
#  It is the only service that ISSUES tokens, so it is the definition of
#  what a token looks like. Everyone else is a verifier.
#
#  WHEN TO RUN IT
#  After editing any file in the list below in auth-service, run:
#     powershell -ExecutionPolicy Bypass -File scripts/sync-security.ps1
#  then recompile every service. Editing a copy in a target service will
#  be silently overwritten the next time this runs.
#
#  Usage:  powershell -File scripts/sync-security.ps1
# =====================================================================

$ErrorActionPreference = 'Stop'
$enc = New-Object System.Text.UTF8Encoding($false)

$root     = Split-Path -Parent $PSScriptRoot
$sourcePkg = 'com.earrings.authservice'

$targets = @{
    'user-service'    = 'com.earrings.userservice'
    'product-service' = 'com.earrings.productservice'
    'cart-service'    = 'com.earrings.cartservice'
    'order-service'   = 'com.earrings.orderservice'
    'payment-service' = 'com.earrings.paymentservice'
}

# file => sub-package inside the target service
$files = [ordered]@{
    'security/AuthenticatedUser.java'       = 'security'
    'security/JwtService.java'              = 'security'
    'security/CsrfCookieFilter.java'         = 'security'
    'security/JwtAuthenticationFilter.java'  = 'security'
    'repository/AuthSessionRepository.java'  = 'repository'
    'entity/Auth.java'                       = 'entity'
    'controller/CsrfController.java'         = 'controller'
}

foreach ($service in $targets.Keys) {
    $targetPkg = $targets[$service]
    foreach ($relative in $files.Keys) {
        $src = Join-Path $root "auth-service\src\main\java\com\earrings\authservice\$($relative -replace '/','\')"
        $sub = $files[$relative]
        $dst = Join-Path $root "$service\src\main\java\$($targetPkg -replace '\.','\')\$sub\$($relative -replace '.*/','')"

        if (-not (Test-Path -LiteralPath $src)) { throw "Missing source: $src" }
        New-Item -ItemType Directory -Force -Path (Split-Path -Parent $dst) | Out-Null

        # Every occurrence of the base package is rewritten -- package
        # declarations AND import statements.
        $text = [System.IO.File]::ReadAllText($src).Replace($sourcePkg, $targetPkg)
        if ($text -match $sourcePkg) { throw "Leftover reference to $sourcePkg in $dst" }
        [System.IO.File]::WriteAllText($dst, $text, $enc)
        Write-Host "  synced  $service/$sub/$($relative -replace '.*/','')"
    }
}

Write-Host "Shared security classes synchronised into $($targets.Count) services."
