🚀 Advanced JavaFX Download Manager
A modern, multi-threaded download manager built with JavaFX, designed for efficient and reliable file downloads. It supports multi-part downloads for faster speeds (where supported by the server) and includes a sleek user interface with a dark/light mode toggle. Download progress and metadata are persisted across application restarts.

✨ Features
Multi-threaded Downloads: Utilizes a thread pool to manage multiple concurrent downloads, improving overall efficiency.

Multi-part Download Support: Divides large files into segments for simultaneous download, significantly boosting speed on compatible servers.

Download Resumption: Automatically resumes interrupted downloads based on saved metadata.

Persistence: Saves download progress, URLs, and file paths to a downloads.json file, allowing you to close and reopen the application without losing track of your downloads.

Modern User Interface: Built with JavaFX and custom CSS for a clean, intuitive, and responsive design.

Dark/Light Mode Toggle: Switch between dark and light themes for a personalized viewing experience.

Real-time Progress, Speed, and ETA: Displays live updates on download progress, current speed, and estimated time of arrival.

Cancel Downloads: Ability to stop ongoing downloads.

🛠️ Technologies Used
Java 21: The core programming language.

JavaFX 21: For building the rich graphical user interface.

Maven: Project management and build automation tool.

Gson (2.13.1): For seamless JSON serialization and deserialization of download metadata.

📋 Prerequisites
Before you begin, ensure you have the following installed on your system:

Java Development Kit (JDK) 21: Download from Oracle or OpenJDK.

Apache Maven: Download and install Maven from Apache Maven Project.

Eclipse IDE (Recommended): Or any other IDE with Maven and JavaFX support.

🚀 Setup and Running
Follow these steps to get your Download Manager up and running:

Clone the Repository (or setup your project):
If you're using a version control system, clone your project. Otherwise, ensure your project structure matches the standard Maven layout (src/main/java, src/main/resources, etc.).

Update pom.xml:
Ensure your pom.xml file includes the necessary JavaFX and Gson dependencies, and the os-maven-plugin for platform-specific JavaFX JARs. The pom.xml should look similar to the one provided in the Canvas (corrected-portable-idm-pom).

Verify Java Files:
Make sure your Java source files (Main.java, Controller.java, DownloadTask.java, DownloadMetadata.java, DownloadStatus.java) are correctly placed in the src/main/java/com/PIDM directory and have the package com.PIDM; declaration at the top.

Verify Resource Files:
Ensure your FXML file (download_manager.fxml) and CSS file (styles.css) are located directly under src/main/resources.

Import into Eclipse (if applicable):

Open Eclipse.

Go to File > Import...

Select Maven > Existing Maven Projects > Next.

Browse to the root directory of your project.

Click Finish.

Force Maven Project Update in Eclipse:

In Eclipse's "Package Explorer," right-click on your project.

Go to Maven > Update Project....

Crucially, check the box for "Force Update of Snapshots/Releases".

Click OK. This will clear any cached errors and re-download necessary plugins and dependencies.

Perform a Full Maven Clean and Install:

Right-click on your project in "Package Explorer."

Go to Run As > Maven Build....

In the "Goals" field, type: clean install

Click Run.

Wait for this to complete successfully (you should see BUILD SUCCESS in the console). This step compiles your code and packages it.

Run the Application:

After the clean install is successful, right-click on your project again.

Go to Run As > Maven Build....

In the "Goals" field, type: clean javafx:run

Click Run.

Your JavaFX Download Manager application should now launch!

💡 Usage
Enter URL: In the provided text field, paste the URL of the file you wish to download.

Click "Download": A directory chooser will appear. Select the destination folder where you want to save the downloaded file.

Monitor Progress: The download will start, and a new entry will appear in the "Active Downloads" section, showing its progress, status, speed, and estimated time of arrival.

Cancel Download: Click the "Cancel" button next to an active download to stop it.

Toggle Theme: Use the "Switch to Dark/Light Mode" button in the top right corner to change the application's theme.

Persistence: Close the application and reopen it; your previous downloads and their states will be loaded automatically.

📂 Project Structure (Key Files)
download-manager/
├── pom.xml                     # Maven Project Object Model file
├── src/
│   ├── main/
│   │   ├── java/
│   │   │   └── com/
│   │   │       └── PIDM/
│   │   │           ├── Main.java           # Main application entry point
│   │   │           ├── Controller.java     # FXML controller for the UI
│   │   │           ├── DownloadTask.java   # Handles download logic (multi-threaded)
│   │   │           ├── DownloadMetadata.java # Data model for persisted downloads
│   │   │           └── DownloadStatus.java # Enum for download states
│   │   └── resources/
│   │       ├── download_manager.fxml     # FXML layout for the main UI
│   │       └── styles.css                # CSS stylesheet for application themes
│   └── test/
│       └── java/
└── downloads.json              # (Generated) Stores download metadata for persistence

⚠️ Notes on Error Handling
Basic error messages (e.g., invalid URL, download failures) are currently printed to the console. For a production-ready application, consider implementing more user-friendly error dialogs.

🔮 Future Enhancements
Pause/Resume Button: Implement explicit pause and resume functionality for active downloads.

Download Queue Management: Allow users to reorder or prioritize downloads.

Download History Filtering: Add options to filter downloads by status (completed, failed, active).

Notifications: Desktop notifications upon download completion or failure.

Error Reporting UI: Display detailed error messages within the application UI.

Settings: Allow users to configure default download directory, concurrent download limits, etc.
