#!/bin/bash

set -e

# Color codes for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Get the script directory
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo "
===============================================================
██╗   ██╗ ██████╗ ██╗██████╗ ██╗    ██╗ █████╗ ██╗     ██╗     
██║   ██║██╔═══██╗██║██╔══██╗██║    ██║██╔══██╗██║     ██║     
██║   ██║██║   ██║██║██║  ██║██║ █╗ ██║███████║██║     ██║     
╚██╗ ██╔╝██║   ██║██║██║  ██║██║███╗██║██╔══██║██║     ██║     
 ╚████╔╝ ╚██████╔╝██║██████╔╝╚███╔███╔╝██║  ██║███████╗███████╗
  ╚═══╝   ╚═════╝ ╚═╝╚═════╝  ╚══╝╚══╝ ╚═╝  ╚═╝╚══════╝╚══════╝
===============================================================
"

echo ""
echo "================================"
echo "AI Security Gateway - Execution"
echo "================================"

# Cleanup function
cleanup() {
    echo -e "\n${YELLOW}Shutting down services...${NC}"
    if [ ! -z "$PYTHON_PID" ]; then
        echo "Stopping Python gRPC server (PID: $PYTHON_PID)..."
        kill $PYTHON_PID 2>/dev/null || true
    fi
    if [ ! -z "$JAVA_PID" ]; then
        echo "Stopping Java Gateway (PID: $JAVA_PID)..."
        kill $JAVA_PID 2>/dev/null || true
    fi
    echo -e "${GREEN}All services stopped.${NC}"
    exit 0
}

# Trap Ctrl+C and call cleanup
trap cleanup SIGINT SIGTERM

# Check if virtual environment exists
if [ ! -d "$PROJECT_ROOT/backbone_AI/.virtualenv" ]; then
    echo -e "${RED}Error: Virtual environment not found!${NC}"
    echo "Please run './scripts/install.sh' first."
    exit 1
fi

# Start Python gRPC Server
echo -e "${BLUE}Starting Python gRPC Server...${NC}"
cd "$PROJECT_ROOT/backbone_AI"
./.virtualenv/bin/python3 main.py &
PYTHON_PID=$!
echo -e "${GREEN}✓ Python gRPC Server started (PID: $PYTHON_PID)${NC}"
echo ""

# Give the gRPC server time to fully initialize
echo -e "${YELLOW}Waiting 30 seconds for gRPC server to fully initialize...${NC}"
for i in {30..1}; do
    sleep 1
done
echo -e "\n"

# Start Java Gateway
echo -e "${BLUE}Starting Java Gateway...${NC}"
cd "$PROJECT_ROOT/gateway"
./mvnw clean spring-boot:run -Dspring-boot.run.jvmArguments="-Djava.net.preferIPv4Stack=true" &
JAVA_PID=$!
echo -e "${GREEN}✓ Java Gateway started (PID: $JAVA_PID)${NC}"
echo ""

echo "================================"
echo "Services Running"
echo "================================"
echo -e "Python gRPC Server: ${GREEN}Running${NC} (PID: $PYTHON_PID)"
echo -e "Java Gateway:       ${GREEN}Running${NC} (PID: $JAVA_PID)"
echo ""
echo -e "${YELLOW}Press Ctrl+C to stop all services${NC}"
echo ""

# Wait for both processes
wait