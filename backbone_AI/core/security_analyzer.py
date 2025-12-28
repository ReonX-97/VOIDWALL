from datetime import datetime

class SecurityAnalyzer:
    """Analyzes requests for security threats using ML models"""

    def __init__(self, redis_client, model_manager, threat_tracker):
        self.redis_client = redis_client
        self.model_manager = model_manager
        self.threat_tracker = threat_tracker

    def analyze_request(self, payload, ip, url, method):
        """
        Analyze a request payload for security threats

        Returns:
            tuple: (risk_level, reason, confidence_score)
        """
        # Get active models from Redis
        active_models = self.redis_client.get_active_models()

        if not active_models:
            print("⚠️ No active models found, allowing request")
            self.threat_tracker.record_request(is_malicious=False)
            return "SAFE", "No active security models configured", 0.0

        # Run analysis with all active models
        for model_config in active_models:
            try:
                model_name = model_config['name']
                model_path = model_config['model_path']
                task_type = model_config['task_type']
                threshold = model_config['threshold']
                malicious_label = model_config['malicious_label']

                # Load model
                detector = self.model_manager.load_model(model_path, task_type)
                if not detector:
                    continue

                # Run detection
                result = detector(payload)[0]

                print(f"🔍 {model_name}: {result['label']} (score: {result['score']:.3f})")

                # Check if malicious
                if result['label'] == malicious_label and result['score'] > threshold:
                    # Log malicious request
                    threat_details = {
                        'timestamp': datetime.now().isoformat(),
                        'ip': ip,
                        'method': method,
                        'url': url,
                        'threat_type': model_name,
                        'confidence': round(result['score'] * 100, 2),
                        'payload_preview': payload[:100] if len(payload) > 100 else payload
                    }

                    self.threat_tracker.record_request(
                        is_malicious=True,
                        threat_details=threat_details
                    )

                    return "MALICIOUS", f"{model_name} Detected", result['score']

            except Exception as e:
                print(f"❌ Error running model {model_config.get('name')}: {e}")
                continue

        # All models passed - request is safe
        self.threat_tracker.record_request(is_malicious=False)
        return "SAFE", "Clean", 0.0