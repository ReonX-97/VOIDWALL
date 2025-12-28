# AI Security Service (Backbone AI)

The intelligent threat detection engine of the AI-Powered Security Gateway. This Python-based service provides real-time ML-powered security analysis using state-of-the-art transformer models.

## 📋 Overview

The AI Security Service analyzes incoming requests for security threats using machine learning models. It provides:
- Real-time threat detection (SQL injection, prompt injection)
- Model management and configuration
- Threat logging and analytics
- RESTful API for management
- gRPC API for high-performance analysis

## 🗂️ Architecture

```
┌────────────────────────────────────────────────┐
│           AI Security Service                  │
│                                                │
│  ┌──────────────────────────────────────────┐  │
│  │  gRPC Server (Port 50051)                │  │
│  │  └─ SecurityService.AnalyzeRequest()     │  │
│  └──────────────────────────────────────────┘  │
│                        │                       │
│                        ▼                       │
│  ┌──────────────────────────────────────────┐  │
│  │  SecurityAnalyzer                        │  │
│  │  ├─ Load Active Models from Redis        │  │
│  │  ├─ Run ML Inference                     │  │
│  │  ├─ Evaluate Threat Level                │  │
│  │  └─ Log Threats                          │  │
│  └──────────────────────────────────────────┘  │
│           │                    │               │
│           ▼                    ▼               │
│  ┌──────────────┐    ┌──────────────────┐      │
│  │ ModelManager │    │  ThreatTracker   │      │
│  │ (Cache)      │    │  (In-Memory)     │      │
│  └──────────────┘    └──────────────────┘      │
│           │                                    │
│           ▼                                    │
│  ┌──────────────────────────────────────────┐  │
│  │  Redis Client                            │  │
│  │  └─ Model configurations storage         │  │
│  └──────────────────────────────────────────┘  │
│                                                │
│  ┌──────────────────────────────────────────┐  │
│  │  REST API (Port 8081)                    │  │
│  │  ├─ /api/models          (Model CRUD)    │  │
│  │  ├─ /api/security/threats (View threats) │  │
│  │  └─ /api/security/stats   (Statistics)   │  │
│  └──────────────────────────────────────────┘  │
└────────────────────────────────────────────────┘
```

## 📁 Project Structure

```
backbone_AI/
├── config/
│   ├── __init__.py
│   └── config.py                  # Configuration management
│
├── core/
│   ├── __init__.py
│   ├── model_manager.py           # ML model loading & caching
│   ├── redis_client.py            # Redis operations
│   ├── security_analyzer.py       # Threat analysis engine
│   └── threat_tracker.py          # Threat logging & statistics
│
├── services/
│   ├── __init__.py
│   ├── grpc_service.py            # gRPC server implementation
│   └── rest_api.py                # Flask REST API
│
├── protocol/
│   ├── api_security.proto         # gRPC protocol definition
│   ├── api_security_pb2.py        # Generated protobuf code
│   └── api_security_pb2_grpc.py   # Generated gRPC code
│
├── main.py                        # Application entry point
├── requirements.txt               # Python dependencies
├── .env                           # Environment variables (Generated using install.sh)
└── README.md                      # This file
```

## 🚀 Getting Started

### Prerequisites

- **Python 3.8+**
- **pip** (Python package manager)
- **Redis** (running instance)
- **Internet connection** (for downloading models from HuggingFace)

### Installation

#### 1. Create Virtual Environment

```bash
cd backbone_AI

# Create virtual environment
python3 -m venv .virtualenv

# Activate virtual environment
source .virtualenv/bin/activate
```

#### 2. Install Dependencies

```bash
pip install -r requirements.txt
```

#### 3. Configure Environment

Create `.env` file:

```env
# Redis Configuration
REDIS_HOST=your-redis-host.com
REDIS_PORT=18210
REDIS_PASSWORD=your-redis-password
REDIS_SSL=False

# Server Configuration
GRPC_PORT=50051
REST_PORT=8081
GRPC_MAX_WORKERS=10

# Model Configuration
MODEL_KEY_PREFIX=security:model:
MODEL_LIST_KEY=security:models
MAX_MALICIOUS_REQUESTS=100
```

#### 4. Run the Service

```bash
python main.py
```

The service will:
1. Initialize Redis connection
2. Load default models (SQL injection, prompt injection)
3. Start gRPC server on port 50051
4. Start REST API on port 8081

## 🔧 Configuration

### Environment Variables

| Variable | Description | Default |
|----------|-------------|---------|
| `REDIS_HOST` | Redis server hostname | localhost |
| `REDIS_PORT` | Redis server port | 6379 |
| `REDIS_PASSWORD` | Redis password | "" |
| `REDIS_SSL` | Enable SSL for Redis | False |
| `GRPC_PORT` | gRPC server port | 50051 |
| `REST_PORT` | REST API port | 8081 |
| `GRPC_MAX_WORKERS` | gRPC thread pool size | 10 |
| `MODEL_KEY_PREFIX` | Redis key prefix for models | security:model: |
| `MAX_MALICIOUS_REQUESTS` | Max threats to store | 100 |

### Default Models

On first run, these models are automatically initialized:

1. **SQL Injection Detector**
   - Model: `cssupport/mobilebert-sql-injection-detect`
   - Type: Text classification
   - Threshold: 0.9
   - Detects SQL injection attempts

2. **Prompt Injection Detector**
   - Model: `protectai/deberta-v3-base-prompt-injection-v2`
   - Type: Text classification
   - Threshold: 0.8
   - Detects prompt injection attacks

## 📖 API Documentation

### gRPC API

#### AnalyzeRequest

Analyzes a request for security threats.

**Request:**
```protobuf
message RequestPayload {
  string method = 1;      // HTTP method (GET, POST, etc.)
  string url = 2;         // Request URL
  string body = 3;        // Request body
  string ip_address = 4;  // Client IP address
}
```

**Response:**
```protobuf
message RiskAssessment {
  RiskLevel risk_level = 1;     // SAFE, SUSPICIOUS, or MALICIOUS
  string reason = 2;            // Detection reason
  float confidence_score = 3;   // Confidence (0.0 - 1.0)
}
```

**Python Client Example:**
```python
import grpc
from protocol import api_security_pb2, api_security_pb2_grpc

channel = grpc.insecure_channel('localhost:50051')
stub = api_security_pb2_grpc.SecurityServiceStub(channel)

request = api_security_pb2.RequestPayload(
    method="POST",
    url="/api/users",
    body='{"query": "SELECT * FROM users"}',
    ip_address="192.168.1.1"
)

response = stub.AnalyzeRequest(request)
print(f"Risk: {response.risk_level}, Reason: {response.reason}")
```

### REST API

#### Model Management

##### List All Models
```bash
GET /api/models
```

Response:
```json
{
  "models": [
    {
      "id": "sql-injection-detector",
      "name": "SQL Injection Detector",
      "model_path": "cssupport/mobilebert-sql-injection-detect",
      "task_type": "text-classification",
      "threshold": 0.9,
      "enabled": true,
      "malicious_label": "LABEL_1"
    }
  ],
  "count": 2
}
```

##### Get Specific Model
```bash
GET /api/models/{model_id}
```

##### Create Model
```bash
POST /api/models
Content-Type: application/json

{
  "id": "xss-detector",
  "name": "XSS Attack Detector",
  "model_path": "org/xss-detection-model",
  "task_type": "text-classification",
  "threshold": 0.85,
  "malicious_label": "XSS",
  "description": "Detects cross-site scripting attacks",
  "enabled": true
}
```

##### Update Model
```bash
PUT /api/models/{model_id}
Content-Type: application/json

{
  "name": "Updated SQL Detector",
  "threshold": 0.95
}
```

##### Delete Model
```bash
DELETE /python/api/models/{model_id}
```

##### Toggle Model Status
```bash
PATCH /python/api/models/{model_id}/toggle
```

##### Clear Model Cache
```bash
POST /python/api/models/cache/clear
```

#### Security Analytics

##### View Detected Threats
```bash
GET /python/api/security/threats
```

Response:
```json
{
  "threats": [
    {
      "timestamp": "2025-12-27T12:30:45",
      "ip": "192.168.1.100",
      "method": "POST",
      "url": "/api/users",
      "threat_type": "SQL Injection Detector",
      "confidence": 95.2,
      "payload_preview": "SELECT * FROM users WHERE id=1 OR 1=1"
    }
  ],
  "count": 1
}
```

##### Get Security Statistics
```bash
GET /python/api/security/stats
```

Response:
```json
{
  "total_requests": 1000,
  "malicious_count": 15,
  "safe_count": 985,
  "safety_index": 98.5,
  "threat_rate": 1.5,
  "last_reset": "2025-12-27T00:00:00"
}
```

##### Reset Statistics
```bash
POST /python/api/security/stats/reset
```

##### Clear Threat Logs
```bash
DELETE /python/api/security/threats/clear
```

##### Health Check
```bash
GET /python/api/security/health
```

Response:
```json
{
  "status": "healthy",
  "service": "AI Security Service",
  "grpc_port": 50051,
  "rest_port": 8081,
  "redis_status": "connected",
  "active_models": 2,
  "cached_models": 2,
  "timestamp": "2025-12-27T12:30:45"
}
```

## 🧪 Testing

### Test gRPC Service

```bash
# Install grpcurl
# macOS: brew install grpcurl
# Linux: see https://github.com/fullstorydev/grpcurl

# List services
grpcurl -plaintext localhost:50051 list

# Test analysis
grpcurl -plaintext -d '{
  "method": "POST",
  "url": "/test",
  "body": "SELECT * FROM users",
  "ip_address": "127.0.0.1"
}' localhost:50051 com.secure.gateway.grpc.SecurityService/AnalyzeRequest
```

### Test REST API

```bash
# Health check
curl http://localhost:8080/python/api/security/health

# List models
curl http://localhost:8080/python/api/models

# View threats
curl http://localhost:8080/python/api/security/threats

# Get statistics
curl http://localhost:8080/python/api/security/stats
```

### Unit Tests

```bash
# Run all tests
pytest

# Run with coverage
pytest --cov=core --cov=services
```

## 🛠️ Development

### Adding a New Model

1. **Configure model in Redis** (via REST API or Gateway dashboard)
2. **Model loads automatically** on first use
3. **No code changes needed!**

Example:
```bash
curl -X POST http://localhost:8080/python/api/models \
  -H "Content-Type: application/json" \
  -d '{
    "id": "custom-detector",
    "name": "Custom Threat Detector",
    "model_path": "username/model-name",
    "task_type": "text-classification",
    "threshold": 0.8,
    "malicious_label": "MALICIOUS",
    "enabled": true
  }'
```

### Customizing the Analyzer

Edit `core/security_analyzer.py` to add custom logic:

```python
def analyze_request(self, payload, ip, url, method):
    # Your custom pre-processing
    payload = self.preprocess(payload)
    
    # Run model analysis
    for model_config in self.redis_client.get_active_models():
        result = self.run_model(model_config, payload)
        
        # Your custom post-processing
        if self.is_malicious(result):
            return self.handle_threat(result)
    
    return "SAFE", "Clean", 0.0
```

### Regenerating gRPC Code

After modifying `protocol/api_security.proto`:

```bash
cd protocol

python -m grpc_tools.protoc \
  -I. \
  --python_out=. \
  --grpc_python_out=. \
  api_security.proto
```

## 🐛 Troubleshooting

### gRPC Server Won't Start

**Issue**: Port 50051 already in use
```bash
# Find process
lsof -i :50051

# Kill process
kill -9 <PID>
```

**Issue**: Cannot import grpc modules
```bash
# Reinstall grpc tools
pip install grpcio grpcio-tools --upgrade
```

### Models Not Loading

**Issue**: HuggingFace download fails
```bash
# Check internet connection
ping huggingface.co

# Try manual download
from transformers import pipeline
model = pipeline(
            "text-classification", 
            model="cssupport/mobilebert-sql-injection-detect"
        )
```

**Issue**: Out of memory
```bash
# Reduce model cache
# Edit config.py
MAX_CACHED_MODELS = 2

# Or clear cache
curl -X POST http://localhost:8080/python/api/models/cache/clear
```

### Redis Connection Issues

**Issue**: Cannot connect to Redis
```bash
# Test Redis connection
redis-cli -h your-host -p 18210 -a password ping

# Check environment variables
cat .env | grep REDIS
```

**Solution**: Verify `.env` file has correct credentials.

### Performance Issues

**Issue**: Slow inference
- Use smaller/faster models
- Increase `GRPC_MAX_WORKERS`
- Add model caching
- Use GPU if available

```python
# Enable GPU (if available)
import torch
device = torch.device("cuda" if torch.cuda.is_available() else "cpu")
```

## 📊 Monitoring

### Logging

Configure logging in `main.py`:

```python
import logging

logging.basicConfig(
    level=logging.INFO,
    format='%(asctime)s - %(name)s - %(levelname)s - %(message)s'
)
```

### Metrics

Monitor via REST API:

```bash
# Service health
curl http://localhost:8080/python/api/security/health

# Cached models count
curl http://localhost:8080/python/api/security/health | jq '.cached_models'

# Threat statistics
curl http://localhost:8080/python/api/security/stats
```

## 🔒 Security Considerations

1. **API Security**: Implement authentication for REST API
2. **gRPC Security**: Use TLS for production
3. **Model Security**: Validate model sources
4. **Input Validation**: Sanitize all inputs
5. **Rate Limiting**: Limit requests per IP
6. **Logging**: Don't log sensitive data

## 📈 Performance Tuning

### Model Caching

Models are cached in memory after first load:

```python
# core/model_manager.py
class ModelManager:
    def __init__(self):
        self.model_cache = {}  # In-memory cache
```

### Concurrency

Adjust gRPC thread pool:

```env
GRPC_MAX_WORKERS=20  # Increase for higher concurrency
```

### Memory Management

```python
# Clear specific model from cache
model_manager.model_cache.pop('model_path')

# Clear all cache
model_manager.clear_cache()
```

## 🤝 Contributing

See main [README.md](../README.md#contributing) for contribution guidelines.

---

**Part of the AI-Powered API Security Gateway Project**

[← Back to Main Documentation](../README.md)