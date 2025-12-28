#!/bin/bash

API_URL="http://localhost:8080/api/routes"

echo "🚀 Migrating routes to Redis..."

# NASA API Route
echo "📡 Adding NASA API route..."
curl -X POST "$API_URL" \
  -H "Content-Type: application/json" \
  -d '{
    "id": "nasa-api",
    "uri": "https://api.nasa.gov/",
    "predicates": ["Path=/nasa-api/**"],
    "filters": ["StripPrefix=1"],
    "order": 0,
    "enabled": true
  }'

echo ""

# Gemini API Route
echo "🤖 Adding Gemini API route..."
curl -X POST "$API_URL" \
  -H "Content-Type: application/json" \
  -d '{
    "id": "gemini-api",
    "uri": "https://generativelanguage.googleapis.com/",
    "predicates": ["Path=/gemini-api/**"],
    "filters": ["StripPrefix=1"],
    "order": 0,
    "enabled": true
  }'

echo ""

# ChatGPT API Route
echo "💬 Adding ChatGPT API route..."
curl -X POST "$API_URL" \
  -H "Content-Type: application/json" \
  -d '{
    "id": "chat-gpt-api",
    "uri": "https://api.openai.com/",
    "predicates": ["Path=/chat-gpt-api/**"],
    "filters": ["StripPrefix=1"],
    "order": 0,
    "enabled": true
  }'

echo ""
echo "✅ Migration complete! Check your dashboard at http://localhost:8080/dashboard"