from collections import deque
from datetime import datetime
from config.config import Config


class ThreatTracker:
    """Tracks malicious requests and security statistics"""

    def __init__(self):
        self.malicious_requests = deque(maxlen=Config.MAX_MALICIOUS_REQUESTS)
        self.stats = {
            'total_requests': 0,
            'malicious_count': 0,
            'safe_count': 0,
            'last_reset': datetime.now().isoformat()
        }

    def record_request(self, is_malicious, threat_details=None):
        """Record a request"""
        self.stats['total_requests'] += 1

        if is_malicious:
            self.stats['malicious_count'] += 1
            if threat_details:
                self.malicious_requests.append(threat_details)
        else:
            self.stats['safe_count'] += 1

    def get_threats(self):
        """Get all recorded threats"""
        return list(self.malicious_requests)

    def get_stats(self):
        """Get security statistics with calculated metrics"""
        total = self.stats['total_requests']
        malicious = self.stats['malicious_count']
        safe = self.stats['safe_count']

        safety_index = round((safe / total * 100) if total > 0 else 100, 2)
        threat_rate = round((malicious / total * 100) if total > 0 else 0, 2)

        return {
            'total_requests': total,
            'malicious_count': malicious,
            'safe_count': safe,
            'safety_index': safety_index,
            'threat_rate': threat_rate,
            'last_reset': self.stats['last_reset']
        }

    def reset_stats(self):
        """Reset all statistics"""
        self.stats = {
            'total_requests': 0,
            'malicious_count': 0,
            'safe_count': 0,
            'last_reset': datetime.now().isoformat()
        }

    def clear_threats(self):
        """Clear all threat logs"""
        self.malicious_requests.clear()