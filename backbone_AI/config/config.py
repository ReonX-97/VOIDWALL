import os
from dotenv import load_dotenv

load_dotenv()


class Config:
    """Application configuration from environment variables"""

    # Redis Configuration
    REDIS_HOST = os.getenv('REDIS_HOST', 'localhost')
    REDIS_PORT = int(os.getenv('REDIS_PORT', 6379))
    REDIS_PASSWORD = os.getenv('REDIS_PASSWORD', '')
    REDIS_SSL = os.getenv('REDIS_SSL', 'False').lower() == 'true'

    # Server Configuration
    GRPC_PORT = int(os.getenv('GRPC_PORT', 50051))
    REST_PORT = int(os.getenv('REST_PORT', 8081))
    GRPC_MAX_WORKERS = int(os.getenv('GRPC_MAX_WORKERS', 10))

    # Model Configuration
    MODEL_KEY_PREFIX = os.getenv('MODEL_KEY_PREFIX', 'security:model:')
    MODEL_LIST_KEY = os.getenv('MODEL_LIST_KEY', 'security:models')
    MAX_MALICIOUS_REQUESTS = int(os.getenv('MAX_MALICIOUS_REQUESTS', 100))