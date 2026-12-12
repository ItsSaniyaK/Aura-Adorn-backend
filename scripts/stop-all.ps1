# =====================================================================
#  scripts/stop-all.ps1
# =====================================================================
#  Stops any running services on ports 8081-8086 and 5173.
# =====================================================================

$ports = @(8081, 8082, 8083, 8084, 8085, 8086, 5173)

Write-Host "Stopping all Aura Adorn services..." -ForegroundColor Yellow

$killedCount = 0
foreach ($port in $ports) {
    $connections = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue
    if ($connections) {
        $pids = $connections | Select-Object -ExpandProperty OwningProcess -Unique
        foreach ($p in $pids) {
            try {
                $proc = Get-Process -Id $p -ErrorAction SilentlyContinue
                if ($proc) {
                    Write-Host "Stopping process $($proc.ProcessName) (PID: $p) on port $port..." -ForegroundColor Green
                    Stop-Process -Id $p -Force -ErrorAction SilentlyContinue
                    $killedCount++
                }
            } catch {
                Write-Warning "Could not stop PID $p : $_"
            }
        }
    }
}

if ($killedCount -eq 0) {
    Write-Host "No active services were found running on ports 8081-8086 or 5173." -ForegroundColor Cyan
} else {
    Write-Host "Stopped $killedCount process(es)." -ForegroundColor Cyan
}
