#!/bin/bash
# monitor_build.sh

BUILD_DIR="/home/mjvasquez.guest/cerbero-build/logs/android_arm64"

echo "=== WPEWebKit Build Monitor ==="

while true; do
    clear
    echo "Current Time: $(date)"
    echo "-----------------------------------"

    # Check VM Memory
    echo "VM Memory Usage:"
    free -h | grep -E "Mem|Total"
    echo "-----------------------------------"

    # Find the most recently modified log file
    LATEST_LOG=$(ls -t "$BUILD_DIR"/*.log 2>/dev/null | head -n 1)

    if [ -z "$LATEST_LOG" ]; then
        echo "No logs found yet. Waiting for build to start..."
    else
        LOG_NAME=$(basename "$LATEST_LOG")
        echo "Monitoring: $LOG_NAME"
        echo "-----------------------------------"

        # Show last 10 lines
        tail -n 10 "$LATEST_LOG"

        # Try to find progress if it's a compile log
        if [[ "$LOG_NAME" == *"compile"* ]]; then
            PROGRESS=$(grep -o "\[[0-9]*/[0-9]*\]" "$LATEST_LOG" | tail -n 1)
            if [ ! -z "$PROGRESS" ]; then
                echo ""
                echo "CURRENT PROGRESS: $PROGRESS"
            fi
        fi
    fi

    echo "-----------------------------------"
    echo "Ctrl+C to stop monitoring."
    sleep 10
done
