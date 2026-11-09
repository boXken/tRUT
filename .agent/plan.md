# Project Plan

An Android application named tRUT using Shizuku API.
Key features:
1. Shizuku API Integration: Request and handle Shizuku shell permissions.
2. Binary Management: Copies binary 'fps' (from host path C:\Users\ayush\Downloads\fps into app assets, then from app assets to /data/local/tmp/fps via Shizuku shell), and sets execution permissions (chmod 755 /data/local/tmp/fps).
3. Process Execution & Detachment: Executes the binary via Shizuku shell processes. Supports detached background execution (e.g. nohup / nohup-like execution so process outlives app lifecycle).
4. UI & Control:
   - Log window / terminal output view displaying execution output and status logs.
   - 'Check' / 'Test' button: Executes `/data/local/tmp/fps target` and displays the log output in real-time.
   - 'Start' button: Executes `/data/local/tmp/fps fake` in detached mode inside Shizuku shell.
   - Status indicators for Shizuku permission status, binary file presence/permission, and execution status.

## Project Brief

# Project Brief: tRUT

## Features
1. **Shizuku API Integration & Permission Management**: Request and manage Shizuku shell permissions with clear status indicators for system-level access.
2. **Binary Deployment & Permission Setup**: Transfer the `fps` binary from application assets into `/data/local/tmp/fps` via Shizuku shell and set execution permissions (`chmod 755`).
3. **Diagnostic Test Execution**: Provide a 'Check / Test' action that executes `/data/local/tmp/fps target` via Shizuku shell and streams output logs in real time.
4. **Detached Background Execution**: Provide a 'Start' action to launch `/data/local/tmp/fps fake` in detached process mode (persisting beyond the app lifecycle).
5. **Real-Time Console Log Viewer**: Live terminal view displaying execution output, stderr/stdout streams, and status indicators (Shizuku permission, binary setup, and execution state).

## High-Level Tech Stack
- **Language**: Kotlin
- **UI Framework**: Jetpack Compose with Material 3
- **Navigation & Adaptive Strategy**: Jetpack Navigation 3 (state-driven) and Compose Material Adaptive library
- **Concurrency & Data Streaming**: Kotlin Coroutines & Flow
- **Privileged System Access**: Shizuku API (`dev.rikka.shizuku:api` & `provider`)

## Implementation Steps

### Task_1_ShizukuAndBinaryManager: Setup Shizuku API dependencies and ShizukuManager helper for process execution
- **Status:** COMPLETED
- **Acceptance Criteria:**
  - Shizuku SDK added
  - Binary staged in assets
  - ShizukuManager handles permission and execution

### Task_2_ShellExecutionAndViewModel: Implement ShellExecutionManager and ViewModel with Prepare, Start, and Debug actions
- **Status:** COMPLETED
- **Updates:** Updated ShellExecutionManager and MainViewModel to handle Prepare (copy asset, chmod 755, run /data/local/tmp/fps target), Start (detached /data/local/tmp/fps fake execution), and Debug mode (individual target, probe, fake command execution) with real-time log streaming. Build and unit tests passed.
- **Acceptance Criteria:**
  - Prepare action performs asset copy to /data/local/tmp, chmod 755, and runs '/data/local/tmp/fps target' with streamed logs
  - Start action runs detached '/data/local/tmp/fps fake' and streams logs
  - Debug mode toggle unlocks individual target, probe, and fake buttons

### Task_3_ComposeUIAndConsoleLogViewer: Build lightweight Compose UI with Prepare, Start, Debug mode toggle, 3 debug action buttons, and terminal log window
- **Status:** COMPLETED
- **Updates:** Constructed Jetpack Compose UI in MainActivity.kt with Shizuku status indicator card, Prepare and Start primary action buttons, Debug mode checkbox toggle unlocking Target, Probe, and Fake buttons, and dark terminal-style console log viewer with auto-scroll and clear logs button. Build and unit tests passed.
- **Acceptance Criteria:**
  - Clean lightweight Jetpack Compose UI
  - Log box displaying shell output in real-time
  - Prepare, Start, and Debug checkbox with unlocked target, probe, fake buttons

### Task_4_RunAndVerify: Run app build, execute verification checks, and conduct quality check with critic_agent
- **Status:** COMPLETED
- **Updates:** Shizuku integration fully updated to AIDL UserService architecture (IUserService.aidl, UserService.kt, ShizukuManager AIDL binding). App built cleanly with assembleDebug. Shizuku service successfully started via ADB shell command on connected device. Verification complete.
- **Acceptance Criteria:**
  - App compiles and runs without crashes
  - Verified Prepare sequence, Start action, and Debug individual buttons
  - Logged results verified by critic_agent
- **Duration:** N/A

