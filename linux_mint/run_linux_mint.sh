#!/bin/bash
# Sptites & Stuff launcher for Linux Mint

# Ensure python3 and dependencies are available
if ! python3 -c "import tkinter, PIL" &> /dev/null; then
    echo "Installing required dependencies for Linux Mint..."
    sudo apt-get update && sudo apt-get install -y python3-tk python3-pil python3-pil.imagetk
fi

DIR="$( cd "$( dirname "${BASH_SOURCE[0]}" )" >/dev/null 2>&1 && pwd )"
python3 "$DIR/sptites_and_stuff.py"
