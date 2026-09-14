$body = @{ username='ADMIN'; password='CANEYA' } | ConvertTo-Json
Write-Output "REQUEST_JSON:"
Write-Output $body
try {
  $resp = Invoke-RestMethod -Uri 'http://localhost:8080/auth/login' -Method Post -ContentType 'application/json' -Body $body -TimeoutSec 10
  Write-Output "RESPONSE:"
  $resp | ConvertTo-Json -Depth 5

  # Extraer token y llamar debug-token
  $token = $resp.token
  Write-Output "\nEXTRACTED_TOKEN:"; Write-Output $token
  $headers = @{ Authorization = "Bearer $token" }
  try {
    $dbg = Invoke-RestMethod -Uri 'http://localhost:8080/auth/debug-token' -Method Post -Headers $headers -TimeoutSec 10
    Write-Output "DEBUG_TOKEN_RESPONSE:"; $dbg | ConvertTo-Json -Depth 5
  } catch { Write-Error ("Debug token call failed: {0}" -f $_.Exception.Message) }

  # Llamar endpoint protegido de ejemplo
  try {
    $clients = Invoke-RestMethod -Uri 'http://localhost:8080/api/clientes/listar' -Method Get -Headers $headers -TimeoutSec 10
    Write-Output "CLIENTES_RESPONSE:"; $clients | ConvertTo-Json -Depth 5
  } catch { Write-Error ("Clientes call failed: {0}" -f $_.Exception.Message) }

} catch {
  Write-Error $_.Exception.Message
  exit 2
}
