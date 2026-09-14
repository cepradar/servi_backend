# list_java_cmdlines.ps1
Get-Process -Name java -ErrorAction SilentlyContinue | ForEach-Object {
    $procId = $_.Id
    $proc = Get-CimInstance Win32_Process -Filter "ProcessId=$procId" -ErrorAction SilentlyContinue
    if ($proc) {
        Write-Output "PID: $procId"
        Write-Output $proc.CommandLine
        Write-Output "----"
    }
}
