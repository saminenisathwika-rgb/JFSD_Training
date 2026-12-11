#!/usr/bin/env bash
# Usage: ./data/import.sh [mongodb-uri]
URI="${1:-mongodb://localhost:27017/approval_flow_db}"
cd "$(dirname "$0")"
mongoimport --uri="$URI" --collection=users    --jsonArray --drop --file=users.json
mongoimport --uri="$URI" --collection=requests --jsonArray --drop --file=requests.json
