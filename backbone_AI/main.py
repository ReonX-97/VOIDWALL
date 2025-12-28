import time
from threading import Thread
from core.model_manager import ModelManager
from core.redis_client import RedisClient
from core.security_analyzer import SecurityAnalyzer
from core.threat_tracker import ThreatTracker
from services.grpc_service import GrpcServer
from services.rest_api import RestAPI


def main():
    """Main entry point for the AI Security Service"""
    print("=" * 38)
    print("||🚀 AI Security Service Starting...||")
    print("=" * 38)

    # Initialize components
    print("\n📦 Initializing components...")

    redis_client = RedisClient()
    print("✅ Redis client initialized")

    model_manager = ModelManager()
    print("✅ Model manager initialized")

    threat_tracker = ThreatTracker()
    print("✅ Threat tracker initialized")

    security_analyzer = SecurityAnalyzer(
        redis_client=redis_client,
        model_manager=model_manager,
        threat_tracker=threat_tracker
    )
    print("✅ Security analyzer initialized")

    # Initialize Redis with default models
    try:
        redis_client.initialize_default_models()
    except Exception as e:
        print(f"⚠️ Warning: Could not initialize Redis models: {e}")

    # Start gRPC server in a separate thread
    print("\n🔧 Starting gRPC server...")
    grpc_server = GrpcServer(security_analyzer)
    grpc_thread = Thread(target=grpc_server.start, daemon=True)
    grpc_thread.start()

    # Give gRPC server time to start
    time.sleep(2)

    # Start REST API (blocking)
    print("\n🔧 Starting REST API...")
    rest_api = RestAPI(
        redis_client=redis_client,
        model_manager=model_manager,
        threat_tracker=threat_tracker
    )

    try:
        rest_api.run()
    except KeyboardInterrupt:
        print("\n\n👋 Shutting down AI Security Service...")
        grpc_server.stop()
        print("✅ Shutdown complete")


if __name__ == '__main__':
    main()