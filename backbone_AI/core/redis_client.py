import redis
import json
from datetime import datetime
from config.config import Config


class RedisClient:
    """Redis client wrapper for model management"""

    def __init__(self):
        self.client = redis.Redis(
            host=Config.REDIS_HOST,
            port=Config.REDIS_PORT,
            password=Config.REDIS_PASSWORD,
            ssl=Config.REDIS_SSL,
            decode_responses=True
        )

    def ping(self):
        """Test Redis connection"""
        return self.client.ping()

    def get_model(self, model_id):
        """Get a single model by ID"""
        model_json = self.client.get(f"{Config.MODEL_KEY_PREFIX}{model_id}")
        return json.loads(model_json) if model_json else None

    def get_all_models(self):
        """Get all models"""
        model_ids = self.client.smembers(Config.MODEL_LIST_KEY)
        models = []

        for model_id in model_ids:
            model = self.get_model(model_id)
            if model:
                models.append(model)

        return models

    def get_active_models(self):
        """Get all enabled models"""
        all_models = self.get_all_models()
        return [m for m in all_models if m.get('enabled', True)]

    def model_exists(self, model_id):
        """Check if model exists"""
        return self.client.sismember(Config.MODEL_LIST_KEY, model_id)

    def save_model(self, model_data):
        """Save or update a model"""
        model_id = model_data['id']

        # Add to set if new
        self.client.sadd(Config.MODEL_LIST_KEY, model_id)

        # Save model data
        self.client.set(
            f"{Config.MODEL_KEY_PREFIX}{model_id}",
            json.dumps(model_data)
        )

    def delete_model(self, model_id):
        """Delete a model"""
        self.client.srem(Config.MODEL_LIST_KEY, model_id)
        self.client.delete(f"{Config.MODEL_KEY_PREFIX}{model_id}")

    def get_model_count(self):
        """Get total number of models"""
        return self.client.scard(Config.MODEL_LIST_KEY)

    def initialize_default_models(self):
        """Initialize Redis with default models if empty"""
        if self.get_model_count() == 0:
            print("📦 Initializing default models in Redis...")

            default_models = [
                {
                    'id': 'sql-injection-detector',
                    'name': 'SQL Injection Detector',
                    'model_path': 'cssupport/mobilebert-sql-injection-detect',
                    'task_type': 'text-classification',
                    'threshold': 0.9,
                    'enabled': True,
                    'malicious_label': 'SQLi',
                    'description': 'Detects SQL injection attempts in request payloads',
                    'created_at': datetime.now().isoformat()
                },
                {
                    'id': 'prompt-injection-detector',
                    'name': 'Prompt Injection Detector',
                    'model_path': 'protectai/deberta-v3-base-prompt-injection-v2',
                    'task_type': 'text-classification',
                    'threshold': 0.9,
                    'enabled': True,
                    'malicious_label': 'PROMinj',
                    'description': 'Detects prompt injection attacks in AI/LLM contexts',
                    'created_at': datetime.now().isoformat()
                }
            ]

            for model in default_models:
                self.save_model(model)

            print("✅ Default models initialized in Redis")
        else:
            print(f"✅ Found {self.get_model_count()} models in Redis")