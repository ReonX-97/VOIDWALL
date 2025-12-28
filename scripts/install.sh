#!/bin/bash

set -e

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
echo "=================================="
echo "AI Security Gateway - Installation"
echo "=================================="

# Color codes for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

# Get the script directory
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(dirname "$SCRIPT_DIR")"

echo -e "${YELLOW}Project root: $PROJECT_ROOT${NC}\n"

# Check prerequisites
echo "Checking prerequisites..."

if ! command -v python3 &> /dev/null; then
    echo -e "${RED}Error: python3 is not installed${NC}"
    exit 1
fi

if ! command -v java &> /dev/null; then
    echo -e "${RED}Error: Java is not installed${NC}"
    exit 1
fi

echo -e "${GREEN}✓ Prerequisites satisfied${NC}\n"

# Setup environment variables
echo "================================"
echo "Setting Up Environment"
echo "================================"

if [ -f "$SCRIPT_DIR/setenv.sh" ]; then
    echo -e "${BLUE}Running setenv.sh...${NC}"
    cd "$PROJECT_ROOT"
    source "$SCRIPT_DIR/setenv.sh"
    echo -e "${GREEN}✓ Environment configured${NC}\n"
else
    echo -e "${YELLOW}Warning: setenv.sh not found. Skipping environment setup.${NC}"
    echo -e "${YELLOW}Please create and run setenv.sh manually before execution.${NC}\n"
fi

# Install Python backend
echo "================================"
echo "Installing Python Backend (AI)"
echo "================================"

cd "$PROJECT_ROOT/backbone_AI"

echo "Creating virtual environment..."
python3 -m venv .virtualenv

echo "Upgrading pip..."
.virtualenv/bin/pip3 install --upgrade pip

echo "Installing Python dependencies..."
.virtualenv/bin/pip3 install --force-reinstall --no-cache-dir -r requirements.txt

echo -e "${GREEN}✓ Python backend installed successfully${NC}\n"

# Install Java Gateway
echo "================================"
echo "Installing Java Gateway"
echo "================================"

cd "$PROJECT_ROOT/gateway"

echo "Cleaning and compiling Maven project..."
mvn clean compile

echo "Installing Maven project..."
mvn install -DskipTests

echo -e "${GREEN}✓ Java gateway installed successfully${NC}\n"

# Summary
echo "================================"
echo "Installation Complete!"
echo "================================"
echo -e "${GREEN}All components have been installed successfully.${NC}"
echo ""
echo "Next steps:"
echo "  1. Verify environment variables in .env file"
echo "  2. Verify environment variables in application.yaml file"
echo "  3. Run './scripts/execute.sh' to start the services"
echo ""