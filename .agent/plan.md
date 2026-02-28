# Project Plan

I want an app called Connections Buddy to help me solve the NYT Connections puzzle. Basically, I will take a screen grab of the puzzle and share it to the app. The app will need to read the words and create a grid of buttons. I can then choose a color from purple, blue, green, or yellow and assign the color to each of the items. Once an item has had a color assigned, it will move the appropriate row. I like to go for the reverse rainbow so the order of the rows will be purple, blue, green, and yellow. The unassigned buttons will fill in the rest of the rows.

The purpose of the app is to help me try to figure out the categories before making guesses in the actual game. I do not want help making actual guesses.

Let’s consider how we might find the words in the image. It might be easier for me to trace around the buttons and do this calibration step for each different sized screenshot image. Once it is calibrated, then we can just use that same calibration from now on.

Then show the grid of buttons and below a row colors that can be assigned to the words above. The grid should always be 4 x 4. Use consistent sized buttons. And use the colors from Connections.

OCR seems to be doing a terrible job of extracting the words. Plus, there does not seem to be a way to "go back" and try again, or edit the buttons. Let's consider, having a split screen so the user can edit buttons.

Also, I want to be able to retry the image with Gemini. So maybe we can try the local, OCR text processing and have a button to retry using Gemini. And as a last resort, a split screen where the user can edit the buttons.

## Project Brief

# Project Brief: Connections Buddy

## Features
1. **Screenshot Processing & OCR Extraction**: Seamlessly handle incoming shared screenshots of the puzzle and utilize on-device Optical Character Recognition (OCR) to extract the 16 hidden words.
2. **Grid Calibration**: Allow users to manually trace or define the 4x4 grid bounds for their specific device screenshot size. This calibration profile is saved for future automated extractions without requiring the user to re-trace the same dimensions.
3. **Interactive 4x4 Sorting Grid**: Present a consistent, uniform 4x4 grid of buttons containing the extracted words. This interactive grid helps the user visualize the puzzle without making in-game guesses.
4. **Color Assignment & Auto-Sorting**: Display a persistent row of color buttons—exactly matching the NYT colors (Purple, Blue, Green, Yellow)—below the grid. When colors are assigned to items, fully colored rows automatically sort to the top in a "reverse rainbow" order (Purple, Blue, Green, Yellow), while unassigned buttons fill in the rest of the rows below.
5. **OCR Result Review & Retry**: An intermediate screen to review OCR results, with options to \"Retry with Gemini\" (if local OCR is insufficient) or proceed to manual editing.
6. **Split-Screen Manual Editing**: A dedicated UI allowing users to manually correct any misidentified words from the screenshot in a split-screen interface.

## High-Level Tech Stack
* **Kotlin & Jetpack Compose**: The core language and modern UI toolkit for building the interactive, edge-to-edge layout, and dynamic grid sorting following Material Design 3 guidelines.
* **Coroutines**: Essential for performing non-blocking asynchronous operations, specifically OCR text extraction and image cropping.
* **Google ML Kit (Text Recognition)**: The primary tool for executing on-device OCR to read words out of the user-calibrated screenshot sections.
* **Jetpack DataStore & Moshi (with KSP)**: Used strictly for lightweight serialization and persistence of the user's grid calibration coordinates. **KSP (Kotlin Symbol Processing)** is utilized over KAPT for optimal Moshi code generation, avoiding heavier databases.
* **Coil**: For efficiently loading and rendering the screenshot image during the initial manual calibration phase.
* **Google Gemini API (gemini-2.5-flash)**: For highly accurate OCR as a fallback/alternative to local ML Kit, requiring an API key.

## UI Design Image
![UI Design](/Users/dkhawk/AndroidStudioProjects/ConnectionsBuddy/input_images/connections_buddy_ui.jpg)
Image path = /Users/dkhawk/AndroidStudioProjects/ConnectionsBuddy/input_images/connections_buddy_ui.jpg

## Implementation Steps
**Total Duration:** 1m 53s

### Task_5_OCR_Mode_Switch: Implement a setting to switch between improved Local ML Kit OCR and Gemini API (gemini-2.5-flash) OCR, including UI for settings, DataStore persistence, and API key management.
- **Status:** COMPLETED
- **Updates:** Implemented OCR mode switching logic: Added Internet permission and Gemini dependency. Updated DataStore with ocrMode and geminiApiKey. Created a Settings UI (AlertDialog with RadioButtons and OutlinedTextField for API key). Improved Local ML Kit extraction to process the entire cropped image and sort words by coordinates. Implemented Gemini extraction using gemini-2.5-flash with a specific prompt for 16 comma-separated words. Wired up the OCR mode selection based on saved settings, with fallback to Local if Gemini API key is missing. Project builds successfully and all existing unit tests pass.

### Task_6_Setup_Calibration_UI: Add ML Kit dependency. Handle incoming image share intent (ACTION_SEND). Build Calibration UI (using Coil) to adjust a bounding box over the puzzle grid and save coordinates using DataStore.
- **Status:** COMPLETED
- **Updates:** Coder agent confirmed that the functionality for Task_6_Setup_Calibration_UI was already implemented and refined in previous tasks (Task_1_Setup_Calibration and Task_5_OCR_Mode_Switch). This includes handling shared images, the Calibration UI for adjusting grid bounds, and saving coordinates to DataStore.
- **Acceptance Criteria:**
  - App handles shared images
  - Calibration UI allows adjusting grid bounds
  - Coordinates are saved to DataStore
- **Duration:** 20s

### Task_7_OCR_Result_Review_and_Edit_UI: Implement initial OCR extraction (using the mode selected in Task_5). Create an intermediate screen to review OCR results with options to "Retry with Gemini" (re-run OCR using Gemini API) and a split-screen UI for manual word editing.
- **Status:** COMPLETED
- **Updates:** Refinement loop: Coder agent fixed incomplete OCR extraction. Implemented a dynamic, tolerance-based row-grouping algorithm in OcrExtractor.kt to reliably extract and order all 16 words from the cropped image. Added extensive logging for debugging. Confirmed 16-word output and successful compilation and unit tests.
- **Acceptance Criteria:**
  - OCR processes the image and presents results
  - "Retry with Gemini" button re-attempts OCR
  - Split-screen UI allows editing words
  - Edited words are updated in the app's state
  - The implemented UI must match the design provided in /Users/dkhawk/AndroidStudioProjects/ConnectionsBuddy/input_images/connections_buddy_ui.jpg.
- **Duration:** 1m 16s

### Task_8_Interactive_Sorting_UI: Build the main interactive UI with a 4x4 grid of buttons and a color assignment row. Implement auto-sorting logic for completed rows in reverse rainbow order (Purple, Blue, Green, Yellow).
- **Status:** COMPLETED
- **Updates:** Coder agent confirmed that the functionality for Task_8_Interactive_Sorting_UI was already implemented and refined. This includes displaying the 4x4 grid and color buttons, implementing the "paint mode" for color assignment, and auto-sorting rows in reverse rainbow order. The UI matches the design provided in /Users/dkhawk/AndroidStudioProjects/ConnectionsBuddy/input_images/connections_buddy_ui.jpg. No further code changes were needed.
- **Acceptance Criteria:**
  - 4x4 grid and color buttons are displayed
  - Tapping a color assigns it to selected items
  - Fully colored rows sort automatically
  - The implemented UI must match the design provided in /Users/dkhawk/AndroidStudioProjects/ConnectionsBuddy/input_images/connections_buddy_ui.jpg.
- **Duration:** 17s

### Task_9_Run_Verify_Polish: Run and verify application stability (no crashes). Confirm alignment with requirements. Add adaptive app icon and ensure Material 3 Edge-to-Edge display.
- **Status:** IN_PROGRESS
- **Updates:** Critic agent found a critical functional failure: Incomplete OCR Extraction. Only a single word is extracted instead of the expected 16. Reopening task for refinement.
- **Acceptance Criteria:**
  - Project builds successfully
  - App does not crash
  - Material 3 and Edge-to-Edge are applied
  - Adaptive app icon is present
  - Make sure all existing tests pass
- **StartTime:** 2026-02-28 14:39:20 MST

