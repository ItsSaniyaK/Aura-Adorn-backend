# =====================================================================
#  scripts/start-all.ps1
# =====================================================================
#  Launches all 6 Spring Boot microservices and the Vite frontend.
#  Each service runs in its own console window with its own logs.
# =====================================================================

$root = Split-Path -Parent $PSScriptRoot

$env:DATABASE_USERNAME = "root"
$env:DATABASE_PASSWORD = "Saniya"
$env:DATABASE_URL = "jdbc:mysql://localhost:3306/earrings_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"

$services = @(
    @{ Name = "User Service (8081)";    Dir = "user-service";    Jar = "user-service-1.0.0.jar";    Port = 8081 },
    @{ Name = "Auth Service (8082)";    Dir = "auth-service";    Jar = "auth-service-1.0.0.jar";    Port = 8082 },
    @{ Name = "Product Service (8083)"; Dir = "product-service"; Jar = "product-service-1.0.0.jar"; Port = 8083 },
    @{ Name = "Cart Service (8084)";    Dir = "cart-service";    Jar = "cart-service-1.0.0.jar";    Port = 8084 },
    @{ Name = "Payment Service (8085)"; Dir = "payment-service"; Jar = "payment-service-1.0.0.jar"; Port = 8085 },
    @{ Name = "Order Service (8086)";   Dir = "order-service";   Jar = "order-service-1.0.0.jar";   Port = 8086 },
    @{ Name = "Frontend (5173)";        Dir = "frontend";        Command = "npm run dev";            Port = 5173 }
)

Write-Host "==========================================================" -ForegroundColor Cyan
Write-Host " Starting Aura Adorn E-Commerce Platform" -ForegroundColor Cyan
Write-Host "==========================================================" -ForegroundColor Cyan

foreach ($svc in $services) {
    $dir = Join-Path $root $svc.Dir
    $name = $svc.Name
    $port = $svc.Port
    
    if ($port) {
        $inUse = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
        if ($inUse) {
            Write-Host "$name is already running on port $port. Skipping launch." -ForegroundColor Yellow
            continue
        }
    }
    
    if ($svc.Jar) {
        $jarPath = Join-Path $dir "target\$($svc.Jar)"
        if (Test-Path $jarPath) {
            $cmd = "java -jar '$jarPath'"
        } else {
            $cmd = "mvn spring-boot:run"
        }
    } else {
        $cmd = $svc.Command
    }

    Write-Host "Launching $name..." -ForegroundColor Green
    $scriptBlock = "`$env:DATABASE_USERNAME = 'root'; `$env:DATABASE_PASSWORD = 'Saniya'; `$env:DATABASE_URL = 'jdbc:mysql://localhost:3306/earrings_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'; Set-Location '$dir'; try { `$Host.UI.RawUI.WindowTitle = '$name' } catch {}; Write-Host 'Starting $name...' -ForegroundColor Green; $cmd"
    Start-Process powershell -ArgumentList "-NoExit", "-Command", $scriptBlock
}

Write-Host ""
Write-Host "All 7 services have been launched in separate console windows." -ForegroundColor Cyan
Write-Host "Storefront URL: http://localhost:5173" -ForegroundColor Yellow
Write-Host "Default Admin:  admin@earrings.com / Admin@12345" -ForegroundColor Yellow
Write-Host "To stop all services, run: scripts\stop-all.ps1" -ForegroundColor Gray
Write-Host "==========================================================" -ForegroundColor Cyan
