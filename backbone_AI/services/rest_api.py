from datetime import datetime
from flask import Flask, jsonify, request
from flask_cors import CORS
from config.config import Config

class RestAPI:
    """Flask REST API for model management and security analytics"""

    def __init__(self, redis_client, model_manager, threat_tracker):
        self.redis_client = redis_client
        self.model_manager = model_manager
        self.threat_tracker = threat_tracker
        self.app = Flask(__name__)
        CORS(self.app)
        self._register_routes()

    def _register_routes(self):
        """Register all API routes with /api prefix only"""
        # Debug logging
        @self.app.before_request
        def log_request_info():
            from flask import request
            print(f"🔍 Flask received: {request.method} {request.path}")

        # Model Management - All with /api prefix
        self.app.add_url_rule('/api/models', 'get_models', self.get_models, methods=['GET'])
        self.app.add_url_rule('/api/models/<model_id>', 'get_model', self.get_model, methods=['GET'])
        self.app.add_url_rule('/api/models', 'create_model', self.create_model, methods=['POST'])
        self.app.add_url_rule('/api/models/<model_id>', 'update_model', self.update_model, methods=['PUT'])
        self.app.add_url_rule('/api/models/<model_id>', 'delete_model', self.delete_model, methods=['DELETE'])
        self.app.add_url_rule('/api/models/<model_id>/toggle', 'toggle_model', self.toggle_model, methods=['PATCH'])
        self.app.add_url_rule('/api/models/cache/clear', 'clear_cache', self.clear_cache, methods=['POST'])

        # Security Analytics - All with /api prefix
        self.app.add_url_rule('/api/security/threats', 'get_threats', self.get_threats, methods=['GET'])
        self.app.add_url_rule('/api/security/stats', 'get_stats', self.get_stats, methods=['GET'])
        self.app.add_url_rule('/api/security/stats/reset', 'reset_stats', self.reset_stats, methods=['POST'])
        self.app.add_url_rule('/api/security/threats/clear', 'clear_threats', self.clear_threats, methods=['DELETE'])
        self.app.add_url_rule('/api/security/health', 'health_check', self.health_check, methods=['GET'])

    # ==================== Model Management ====================

    def get_models(self):
        """Get all models"""
        try:
            models = self.redis_client.get_all_models()
            return jsonify({
                'models': models,
                'count': len(models)
            })
        except Exception as e:
            return jsonify({'error': str(e)}), 500

    def get_model(self, model_id):
        """Get specific model"""
        try:
            model = self.redis_client.get_model(model_id)
            if not model:
                return jsonify({'error': 'Model not found'}), 404
            return jsonify(model)
        except Exception as e:
            return jsonify({'error': str(e)}), 500

    def create_model(self):
        """Create new model"""
        try:
            data = request.get_json()

            # Validation
            required_fields = ['id', 'name', 'model_path', 'task_type']
            for field in required_fields:
                if field not in data:
                    return jsonify({'error': f'Missing required field: {field}'}), 400

            model_id = data['id']

            # Check if model already exists
            if self.redis_client.model_exists(model_id):
                return jsonify({'error': 'Model with this ID already exists'}), 409

            # Set defaults
            model_data = {
                'id': model_id,
                'name': data['name'],
                'model_path': data['model_path'],
                'task_type': data['task_type'],
                'threshold': data.get('threshold', 0.9),
                'enabled': data.get('enabled', True),
                'malicious_label': data.get('malicious_label', 'LABEL_1'),
                'description': data.get('description', ''),
                'created_at': datetime.now().isoformat(),
                'updated_at': datetime.now().isoformat()
            }

            # Save to Redis
            self.redis_client.save_model(model_data)

            return jsonify({
                'message': 'Model created successfully',
                'model': model_data
            }), 201

        except Exception as e:
            return jsonify({'error': str(e)}), 500

    def update_model(self, model_id):
        """Update existing model"""
        try:
            model_data = self.redis_client.get_model(model_id)

            if not model_data:
                return jsonify({'error': 'Model not found'}), 404

            data = request.get_json()

            # Update fields
            updatable_fields = ['name', 'model_path', 'task_type', 'threshold',
                                'enabled', 'malicious_label', 'description']

            for field in updatable_fields:
                if field in data:
                    model_data[field] = data[field]

            model_data['updated_at'] = datetime.now().isoformat()

            # If model_path changed, clear cache for old model
            if 'model_path' in data:
                self.model_manager.clear_cache()

            # Save to Redis
            self.redis_client.save_model(model_data)

            return jsonify({
                'message': 'Model updated successfully',
                'model': model_data
            })

        except Exception as e:
            return jsonify({'error': str(e)}), 500

    def delete_model(self, model_id):
        """Delete model"""
        try:
            model = self.redis_client.get_model(model_id)

            if not model:
                return jsonify({'error': 'Model not found'}), 404

            # Remove from Redis
            self.redis_client.delete_model(model_id)

            # Clear model cache
            self.model_manager.clear_cache()

            return jsonify({
                'message': 'Model deleted successfully',
                'id': model_id
            })

        except Exception as e:
            return jsonify({'error': str(e)}), 500

    def toggle_model(self, model_id):
        """Enable/disable model"""
        try:
            model_data = self.redis_client.get_model(model_id)

            if not model_data:
                return jsonify({'error': 'Model not found'}), 404

            model_data['enabled'] = not model_data.get('enabled', True)
            model_data['updated_at'] = datetime.now().isoformat()

            self.redis_client.save_model(model_data)

            return jsonify({
                'message': 'Model toggled successfully',
                'id': model_id,
                'enabled': model_data['enabled']
            })

        except Exception as e:
            return jsonify({'error': str(e)}), 500

    def clear_cache(self):
        """Clear model cache"""
        try:
            self.model_manager.clear_cache()
            return jsonify({'message': 'Model cache cleared successfully'})
        except Exception as e:
            return jsonify({'error': str(e)}), 500

    # ==================== Security Analytics ====================

    def get_threats(self):
        """Get recent malicious requests"""
        threats = self.threat_tracker.get_threats()
        return jsonify({
            'threats': threats,
            'count': len(threats)
        })

    def get_stats(self):
        """Get security statistics"""
        return jsonify(self.threat_tracker.get_stats())

    def reset_stats(self):
        """Reset statistics"""
        self.threat_tracker.reset_stats()
        return jsonify({'message': 'Statistics reset successfully'})

    def clear_threats(self):
        """Clear all threat logs"""
        self.threat_tracker.clear_threats()
        return jsonify({'message': 'Threat logs cleared successfully'})

    def health_check(self):
        """Health check endpoint"""
        try:
            self.redis_client.ping()
            redis_status = 'connected'
        except:
            redis_status = 'disconnected'

        active_models = self.redis_client.get_active_models()

        return jsonify({
            'status': 'healthy',
            'service': 'AI Security Service',
            'grpc_port': Config.GRPC_PORT,
            'rest_port': Config.REST_PORT,
            'redis_status': redis_status,
            'active_models': len(active_models),
            'cached_models': self.model_manager.get_cached_model_count(),
            'timestamp': datetime.now().isoformat()
        })

    def run(self):
        """Run Flask REST API"""
        print(f"🌐 REST API running on port {Config.REST_PORT}")
        self.app.run(
            host='127.0.0.1',
            port=Config.REST_PORT,
            debug=False,
            use_reloader=False
        )