# Usage (PowerShell): .\data\import.ps1 [-Uri "mongodb://localhost:27017/approval_flow_db"]
param([string]$Uri = "mongodb://localhost:27017/approval_flow_db")
Set-Location $PSScriptRoot
mongoimport --uri="$Uri" --collection=users    --jsonArray --drop --file=users.json
mongoimport --uri="$Uri" --collection=requests --jsonArray --drop --file=requests.json
