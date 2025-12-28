from threading import Lock
from transformers import pipeline


class ModelManager:
    """Manages ML model loading and caching"""

    def __init__(self):
        self.model_cache = {}
        self.cache_lock = Lock()

    def load_model(self, model_path, task_type):
        """Load a model with caching"""
        with self.cache_lock:
            if model_path in self.model_cache:
                return self.model_cache[model_path]

            print(f"🔥 Loading model: {model_path}")
            try:
                model = pipeline(task_type, model=model_path)
                self.model_cache[model_path] = model
                print(f"✅ Model loaded: {model_path}")
                return model
            except Exception as e:
                print(f"❌ Error loading model {model_path}: {e}")
                return None

    def clear_cache(self):
        """Clear the model cache"""
        with self.cache_lock:
            self.model_cache.clear()
        print("🗑️ Model cache cleared")

    def get_cached_model_count(self):
        """Get number of cached models"""
        return len(self.model_cache)