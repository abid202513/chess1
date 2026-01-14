param(
  [int]$Port = 8080
)

# Serve the frontend directory (script location) using Python's http.server
$dir = $PSScriptRoot
Write-Host "Serving frontend from: $dir"
Write-Host "URL: http://localhost:$Port/index.html"

function Check-Python {
  try {
    & python -V > $null 2>&1
    return $true
  } catch {
    try { & py -3 -V > $null 2>&1; return $true } catch { return $false }
  }
}

if (-not (Check-Python)) {
  Write-Host "Python not found on PATH. Please install Python or ensure 'python' is available." -ForegroundColor Red
  exit 1
}

Write-Host "Starting static server on port $Port... (Ctrl+C to stop)"
python -m http.server $Port --directory "$dir"
