import grpc
from concurrent import futures
from protocol import api_security_pb2, api_security_pb2_grpc
from config.config import Config

class SecurityService(api_security_pb2_grpc.SecurityServiceServicer):
    """gRPC service for security analysis"""

    def __init__(self, security_analyzer):
        self.security_analyzer = security_analyzer
        print("🚀 Initializing AI Security Service...")

    def AnalyzeRequest(self, request_payload, context):
        """Analyze incoming request for security threats"""
        payload = request_payload.body
        ip = request_payload.ip_address
        url = request_payload.url
        method = request_payload.method

        # Perform security analysis
        risk_level, reason, confidence = self.security_analyzer.analyze_request(
            payload, ip, url, method
        )

        # Map risk level to protobuf enum
        risk_level_map = {
            'SAFE': api_security_pb2.RiskAssessment.SAFE,
            'SUSPICIOUS': api_security_pb2.RiskAssessment.SUSPICIOUS,
            'MALICIOUS': api_security_pb2.RiskAssessment.MALICIOUS
        }

        return api_security_pb2.RiskAssessment(
            risk_level=risk_level_map.get(risk_level, api_security_pb2.RiskAssessment.SAFE),
            reason=reason,
            confidence_score=confidence
        )


class GrpcServer:
    """gRPC server wrapper"""

    def __init__(self, security_analyzer):
        self.security_analyzer = security_analyzer
        self.server = None

    def start(self):
        """Start the gRPC server"""
        self.server = grpc.server(
            futures.ThreadPoolExecutor(max_workers=Config.GRPC_MAX_WORKERS)
        )

        api_security_pb2_grpc.add_SecurityServiceServicer_to_server(
            SecurityService(self.security_analyzer),
            self.server
        )

        self.server.add_insecure_port(f'[::]:{Config.GRPC_PORT}')

        print(f"🔒 AI Security Brain (gRPC) running on port {Config.GRPC_PORT}")

        self.server.start()
        self.server.wait_for_termination()

    def stop(self):
        """Stop the gRPC server"""
        if self.server:
            self.server.stop(0)