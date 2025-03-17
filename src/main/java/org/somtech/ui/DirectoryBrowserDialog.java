package org.somtech.ui;

import com.googlecode.lanterna.TerminalPosition;
import com.googlecode.lanterna.TerminalSize;
import com.googlecode.lanterna.gui2.*;
import com.googlecode.lanterna.gui2.dialogs.DialogWindow;
import com.googlecode.lanterna.input.KeyStroke;
import com.googlecode.lanterna.input.KeyType;
import com.googlecode.lanterna.gui2.dialogs.MessageDialog;
import com.googlecode.lanterna.gui2.dialogs.MessageDialogButton;
import com.googlecode.lanterna.gui2.dialogs.TextInputDialog;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.Arrays;
import java.util.Comparator;
import javax.swing.filechooser.FileSystemView;

/**
 * A dialog for browsing and selecting directories using keyboard navigation.
 * Supports both Windows and Unix-like systems.
 */
public class DirectoryBrowserDialog extends DialogWindow {
    private static final Logger log = LoggerFactory.getLogger(DirectoryBrowserDialog.class);

    private final ActionListBox fileListBox;
    private final TextBox currentPathBox;
    private File currentDirectory;
    private String selectedPath;
    private final Button selectButton;
    private final Button cancelButton;
    private boolean isAtRootLevel = false;
    private final boolean isWindows = System.getProperty("os.name").toLowerCase().contains("win");

    /**
     * Constructs a new directory browser dialog.
     *
     * @param title Dialog title
     * @param description Description text
     * @param initialPath Initial directory path
     */
    public DirectoryBrowserDialog(String title, String description, String initialPath) {
        super(title);

        // Initialize directory (existing code)
        try {
            // Initialize current directory to initial path or fallback to user home
            if (initialPath != null && !initialPath.isEmpty()) {
                this.currentDirectory = new File(initialPath);
                if (!this.currentDirectory.exists() || !this.currentDirectory.isDirectory()) {
                    this.currentDirectory = new File(System.getProperty("user.home"));
                }
            } else {
                this.currentDirectory = new File(System.getProperty("user.home"));
            }
        } catch (Exception e) {
            log.error("Error initializing directory: {}", e.getMessage());
            this.currentDirectory = new File(System.getProperty("user.home"));
        }

        // Set up main panel with grid layout
        Panel mainPanel = new Panel();
        mainPanel.setLayoutManager(new GridLayout(1));

        // Add description label if provided
        if (description != null && !description.isEmpty()) {
            mainPanel.addComponent(new Label(description));
        }

        // Current path display
        currentPathBox = new TextBox(new TerminalSize(50, 1));
        currentPathBox.setReadOnly(true);
        currentPathBox.setText(currentDirectory.getAbsolutePath());
        mainPanel.addComponent(new Label("Current Directory:"));
        mainPanel.addComponent(currentPathBox);

        // Help text for navigation
        Panel helpPanel = new Panel();
        helpPanel.setLayoutManager(new GridLayout(1));
        helpPanel.addComponent(new Label("↑/↓: Navigate | Enter: Open folder | Backspace: Go back"));
        helpPanel.addComponent(new Label("Space: Select current directory | Esc: Cancel"));
        mainPanel.addComponent(helpPanel);

        // Directory/file list
        fileListBox = new ActionListBox(new TerminalSize(50, 10));
        fileListBox.setLayoutData(GridLayout.createLayoutData(
                GridLayout.Alignment.FILL,
                GridLayout.Alignment.FILL,
                true,
                true));

        // Add keyboard handler to fileListBox
        fileListBox.setRenderer(new FileListRenderer());

        // Add buttons for selection/cancel
        Panel buttonPanel = new Panel();
        buttonPanel.setLayoutManager(new GridLayout(3).setHorizontalSpacing(1)); // Changed to 3 columns

        selectButton = new Button("Select Current Directory", () -> {
            if (!isAtRootLevel) {
                selectedPath = currentDirectory.getAbsolutePath();
                close();
            }
        });

        // Add New Folder button
        Button newFolderButton = new Button("New Folder", this::createNewFolder);

        cancelButton = new Button("Cancel", () -> {
            selectedPath = null;
            close();
        });

        buttonPanel.addComponent(selectButton);
        buttonPanel.addComponent(newFolderButton); // Add the new folder button
        buttonPanel.addComponent(cancelButton);
        mainPanel.addComponent(buttonPanel);

        // Now that buttons are initialized, set up the file list and input handling
        // Capture keyboard events for navigation
        fileListBox.setInputFilter((interactable, inputEvent) -> {
            if (inputEvent instanceof KeyStroke) {
                KeyStroke keyStroke = (KeyStroke) inputEvent;

                if (keyStroke.getKeyType() == KeyType.Enter) {
                    handleEnterKeyPressed();
                    return false; // Consume the event
                } else if (keyStroke.getKeyType() == KeyType.Backspace) {
                    navigateUp();
                    return false; // Consume the event
                } else if (keyStroke.getKeyType() == KeyType.Escape) {
                    selectedPath = null;
                    close();
                    return false; // Consume the event
                } else if (keyStroke.getKeyType() == KeyType.Character &&
                        keyStroke.getCharacter() == ' ') {
                    // Space selects the current directory
                    if (!isAtRootLevel) {
                        selectedPath = currentDirectory.getAbsolutePath();
                        close();
                    }
                    return false; // Consume the event
                } else if (keyStroke.getKeyType() == KeyType.Character &&
                        keyStroke.getCharacter() == 'n') {
                    // 'n' key creates a new folder
                    if (!isAtRootLevel) {
                        createNewFolder();
                    }
                    return false; // Consume the event
                }
            }
            return true; // Pass other events through
        });

        mainPanel.addComponent(fileListBox);

        // Set the main component
        setComponent(mainPanel);

        // Set window hints
        setHints(Arrays.asList(Hint.CENTERED));

        // Load initial directory contents AFTER everything is initialized
        refreshDirectoryContents();
    }

    /**
     * Create a new folder in the current directory
     */
    private void createNewFolder() {
        // Don't allow folder creation at root level
        if (isAtRootLevel) {
            return;
        }

        // Check if we have write permissions
        if (!currentDirectory.canWrite()) {
            MessageDialog.showMessageDialog(
                    getTextGUI(),
                    "Permission Denied",
                    "You don't have permission to create folders in this directory.",
                    MessageDialogButton.OK
            );
            return;
        }

        // Prompt for folder name
        String folderName = TextInputDialog.showDialog(
                getTextGUI(),
                "New Folder",
                "Enter folder name:",
                ""
        );

        // Check if a name was provided
        if (folderName == null || folderName.trim().isEmpty()) {
            return;
        }

        // Sanitize folder name (remove invalid characters)
        folderName = folderName.trim()
                .replace("/", "_")
                .replace("\\", "_")
                .replace(":", "_")
                .replace("*", "_")
                .replace("?", "_")
                .replace("\"", "_")
                .replace("<", "_")
                .replace(">", "_")
                .replace("|", "_");

        if (folderName.isEmpty()) {
            MessageDialog.showMessageDialog(
                    getTextGUI(),
                    "Invalid Name",
                    "The folder name contains only invalid characters.",
                    MessageDialogButton.OK
            );
            return;
        }

        // Create the new folder
        File newFolder = new File(currentDirectory, folderName);

        // Check if folder already exists
        if (newFolder.exists()) {
            MessageDialog.showMessageDialog(
                    getTextGUI(),
                    "Folder Exists",
                    "A folder with this name already exists.",
                    MessageDialogButton.OK
            );
            return;
        }

        // Try to create the folder
        try {
            if (newFolder.mkdir()) {
                // Refresh the directory listing
                refreshDirectoryContents();

                // Select the new folder in the list
                for (int i = 0; i < fileListBox.getItemCount(); i++) {
                    if (fileListBox.getItemAt(i).toString().equals(folderName)) {
                        fileListBox.setSelectedIndex(i);
                        break;
                    }
                }

                // Show success message
                MessageDialog.showMessageDialog(
                        getTextGUI(),
                        "Success",
                        "Folder created successfully.",
                        MessageDialogButton.OK
                );
            } else {
                MessageDialog.showMessageDialog(
                        getTextGUI(),
                        "Error",
                        "Failed to create folder.",
                        MessageDialogButton.OK
                );
            }
        } catch (Exception e) {
            MessageDialog.showMessageDialog(
                    getTextGUI(),
                    "Error",
                    "Error creating folder: " + e.getMessage(),
                    MessageDialogButton.OK
            );
            log.error("Error creating folder: {}", e.getMessage());
        }
    }

    /**
     * Handle Enter key pressed on a selected item
     */
    private void handleEnterKeyPressed() {
        int selectedIndex = fileListBox.getSelectedIndex();
        if (selectedIndex == -1) return;

        // Get the selected item label
        String selectedItem = fileListBox.getItemAt(selectedIndex).toString();

        // Check if we're at the root level (showing drives on Windows)
        if (isAtRootLevel) {
            if (isWindows) {
                // Navigate to the selected drive on Windows
                try {
                    // Extract drive letter from the display name if needed
                    String drivePath = selectedItem;

                    // If the selected item contains a drive letter followed by a colon
                    // e.g., "C: (Local Disk)", extract just the drive letter part
                    if (selectedItem.length() >= 2 && selectedItem.charAt(1) == ':') {
                        drivePath = selectedItem.substring(0, 2) + "\\";
                    } else if (selectedItem.contains(" ")) {
                        // If it's a display name with spaces, try to extract the drive letter
                        int colonIndex = selectedItem.indexOf(':');
                        if (colonIndex > 0 && colonIndex < 3) {
                            drivePath = selectedItem.substring(0, colonIndex + 1) + "\\";
                        }
                    }

                    // Create a new File with the drive path
                    File driveFile = new File(drivePath);
                    if (driveFile.exists() && driveFile.isDirectory()) {
                        currentDirectory = driveFile;
                        isAtRootLevel = false;
                        refreshDirectoryContents();
                        currentPathBox.setText(currentDirectory.getAbsolutePath());
                    } else {
                        log.error("Selected drive does not exist or is not accessible: {}", drivePath);
                    }
                } catch (Exception e) {
                    log.error("Error navigating to drive: {}", e.getMessage());
                }
            } else {
                // On Unix, this shouldn't happen but handle anyway
                currentDirectory = new File("/");
                isAtRootLevel = false;
                refreshDirectoryContents();
                currentPathBox.setText(currentDirectory.getAbsolutePath());
            }
            return;
        }

        // Handle parent directory entry
        if (selectedItem.equals("..")) {
            navigateUp();
            return;
        }

        // Handle root directory entry
        if (selectedItem.equals("/ (Root)")) {
            currentDirectory = new File("/");
            refreshDirectoryContents();
            currentPathBox.setText(currentDirectory.getAbsolutePath());
            return;
        }

        // Handle "Computer" (show drives) option
        if (selectedItem.equals("Computer (Drives)")) {
            showRootDrives();
            return;
        }

        // Handle "Home Directory" option
        if (selectedItem.equals("Home Directory")) {
            currentDirectory = new File(System.getProperty("user.home"));
            refreshDirectoryContents();
            currentPathBox.setText(currentDirectory.getAbsolutePath());
            return;
        }

        // Check if this is a directory
        File selected = new File(currentDirectory, selectedItem);
        if (selected.isDirectory()) {
            try {
                currentDirectory = selected.getCanonicalFile();
                refreshDirectoryContents();
                currentPathBox.setText(currentDirectory.getAbsolutePath());
            } catch (Exception e) {
                log.error("Error navigating to directory: {}", e.getMessage());
            }
        }
    }

    /**
     * Navigate up to parent directory
     */
    private void navigateUp() {
        if (isAtRootLevel) return;

        File parent = currentDirectory.getParentFile();
        if (parent != null) {
            currentDirectory = parent;
            refreshDirectoryContents();
            currentPathBox.setText(currentDirectory.getAbsolutePath());
        } else {
            // We're at the root of a drive, show special options
            showRootNavigation();
        }
    }

    /**
     * Show special navigation options at root level
     */
    private void showRootNavigation() {
        fileListBox.clearItems();
        isAtRootLevel = false;

        if (isWindows) {
            // On Windows, add option to show all drives
            fileListBox.addItem("Computer (Drives)", () -> {});
        } else {
            // On Unix, add option to go to root
            fileListBox.addItem("/ (Root)", () -> {});
            // Also add option to go to home directory
            fileListBox.addItem("Home Directory", () -> {});
        }

        currentPathBox.setText("Special Locations");
    }

    /**
     * Show all available drives (Windows) or file systems (Unix)
     */
    private void showRootDrives() {
        fileListBox.clearItems();
        isAtRootLevel = true;

        if (isWindows) {
            // Get all available drives on Windows
            File[] roots = File.listRoots();
            if (roots != null) {
                FileSystemView fsv = FileSystemView.getFileSystemView();
                for (File root : roots) {
                    try {
                        String driveLetter = root.getAbsolutePath();
                        String displayName = driveLetter;

                        try {
                            String description = fsv.getSystemDisplayName(root);
                            if (description != null && !description.trim().isEmpty()) {
                                // Keep the drive letter at the beginning for clarity
                                if (!description.startsWith(driveLetter.substring(0, 2))) {
                                    displayName = driveLetter.substring(0, 2) + " " + description;
                                } else {
                                    displayName = description;
                                }
                            }
                        } catch (Exception e) {
                            log.debug("Could not get drive display name: {}", e.getMessage());
                        }

                        // Store the actual path as an identifier
                        final String path = root.getAbsolutePath();
                        fileListBox.addItem(displayName, () -> {});
                    } catch (Exception e) {
                        log.error("Error adding drive to list: {}", e.getMessage());
                    }
                }
            }
            currentPathBox.setText("Computer (Available Drives)");
        } else {
            // On Unix, show root and common directories
            currentDirectory = new File("/");
            isAtRootLevel = false;
            refreshDirectoryContents();
            currentPathBox.setText("/");
        }

        // Add null check before using selectButton
        if (selectButton != null) {
            selectButton.setEnabled(!isAtRootLevel);
        }
    }

    /**
     * Refresh the directory contents display
     */
    private void refreshDirectoryContents() {
        fileListBox.clearItems();

        // If at the root level, don't proceed with normal directory listing
        if (isAtRootLevel) return;

        // Add special navigation options if at filesystem root
        if (currentDirectory.getParentFile() == null) {
            // At filesystem root, add special options
            if (isWindows) {
                fileListBox.addItem("Computer (Drives)", () -> {});
            }

            // Add Home directory option
            String userHome = System.getProperty("user.home");
            if (!currentDirectory.getAbsolutePath().equals(userHome)) {
                fileListBox.addItem("Home Directory", () -> {});
            }
        } else {
            // Not at root, add parent directory entry
            fileListBox.addItem("..", () -> {});
        }

        // List all directories in the current directory
        File[] files = currentDirectory.listFiles(File::isDirectory);
        if (files == null) {
            return;
        }

        // Sort directories alphabetically
        Arrays.sort(files, Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

        for (File file : files) {
            fileListBox.addItem(file.getName(), () -> {});
        }

        // Add null check before using selectButton
        if (selectButton != null) {
            selectButton.setEnabled(!isAtRootLevel);
        }
    }

    /**
     * Show the dialog and get the selected directory path
     *
     * @param textGUI The WindowBasedTextGUI to display the dialog in
     * @return The selected directory path, or null if cancelled
     */
    public String showDialog(WindowBasedTextGUI textGUI) {
        textGUI.addWindowAndWait(this);
        return selectedPath;
    }

    /**
     * Custom renderer for file list items to show directories differently
     */
    private static class FileListRenderer implements InteractableRenderer<ActionListBox> {
        private final InteractableRenderer<ActionListBox> defaultRenderer;

        public FileListRenderer() {
            defaultRenderer = new ActionListRenderer();
        }

        @Override
        public TerminalSize getPreferredSize(ActionListBox component) {
            return defaultRenderer.getPreferredSize(component);
        }

        @Override
        public void drawComponent(TextGUIGraphics graphics, ActionListBox component) {
            defaultRenderer.drawComponent(graphics, component);

            // We can add custom styling here if needed
            // For example, to draw directories in a different color
        }

        @Override
        public TerminalPosition getCursorLocation(ActionListBox component) {
            return defaultRenderer.getCursorLocation(component);
        }
    }

    /**
     * A key value style renderer for ActionListBox
     */
    private static class ActionListRenderer implements InteractableRenderer<ActionListBox> {
        private final AbstractListBox.DefaultListBoxRenderer<Runnable, ActionListBox> listBoxRenderer;

        public ActionListRenderer() {
            listBoxRenderer = new AbstractListBox.DefaultListBoxRenderer<>();
        }

        @Override
        public TerminalSize getPreferredSize(ActionListBox component) {
            return listBoxRenderer.getPreferredSize(component);
        }

        @Override
        public void drawComponent(TextGUIGraphics graphics, ActionListBox component) {
            listBoxRenderer.drawComponent(graphics, component);
        }

        @Override
        public TerminalPosition getCursorLocation(ActionListBox component) {
            return listBoxRenderer.getCursorLocation(component);
        }
    }
}