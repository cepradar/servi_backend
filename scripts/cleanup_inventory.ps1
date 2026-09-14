# cleanup_inventory.ps1
# Lista listener en 8080, muestra procesos java relacionados con el proyecto y los termina.
Try {
    Get-NetTCPConnection -LocalPort 8080 -ErrorAction SilentlyContinue | Select-Object LocalAddress,LocalPort,State,OwningProcess | Format-Table -AutoSize
} Catch {}
Write-Output "---- java processes matching inventory-backend ----"
Get-CimInstance Win32_Process | Where-Object { $_.CommandLine -and ($_.CommandLine -like '*inventory-backend*' -or $_.CommandLine -like '*inventory-backend-1.0.0.jar*') } | Select-Object ProcessId,CommandLine | Format-Table -AutoSize

Write-Output "Killing these PIDs..."
$pids = Get-CimInstance Win32_Process | Where-Object { $_.CommandLine -and ($_.CommandLine -like '*inventory-backend*' -or $_.CommandLine -like '*inventory-backend-1.0.0.jar*') } | Select-Object -ExpandProperty ProcessId
if ($pids) {
    foreach ($kpid in $pids) {
        Try {
            Stop-Process -Id $kpid -Force -ErrorAction Stop
            Write-Output "Killed PID $kpid"
        } Catch {
            Write-Output ("Failed to kill PID {0}: {1}" -f $kpid, $_.Exception.Message)
        }
    }
} else {
    Write-Output 'No matching java processes to kill'
}
