package model;

import model.MemoryHole;
import model.MemoryManager;
import model.Segment;
import javafx.fxml.FXML;
import javafx.fxml.Initializable;
import javafx.geometry.Insets;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.paint.Color;
import javafx.scene.layout.VBox;
import javafx.scene.layout.HBox;

import java.net.URL;
import java.util.*;

/**
 * Controller for the main memory allocation GUI
 */
public class MainController implements Initializable {

    // UI Components
    @FXML private Spinner<Integer> totalMemorySpinner;
    @FXML private Button initializeMemoryButton;
    @FXML private ListView<String> holesListView;
    @FXML private ListView<Process> processListView;
    @FXML private Canvas memoryCanvas;
    @FXML private TextArea reportTextArea;
    @FXML private ComboBox<MemoryManager.AllocationStrategy> strategyComboBox;

    // Process input components
    @FXML private TextField processIdField;
    @FXML private VBox segmentsInputContainer;
    @FXML private Button addSegmentButton;
    @FXML private Button allocateProcessButton;
    @FXML private Button deallocateProcessButton;

    // Initial holes UI (wired from FXML)
    @FXML private VBox initialHolesContainer;
    @FXML private Button addHoleButton;
    @FXML private Button applyHolesButton;

    private MemoryManager memoryManager;
    private List<SegmentInput> segmentInputs = new ArrayList<>();
    private List<HoleInput>    holeInputs    = new ArrayList<>();

    private static final int   CANVAS_HEIGHT      = 150;
    private static final Color UNALLOCATED_COLOR  = Color.web("#E0E0E0");
    private static final Color PREALLOCATED_COLOR = Color.web("#BDBDBD");

    private static final Color[] PROCESS_COLORS = {
        Color.web("#FF6B6B"), Color.web("#4ECDC4"),
        Color.web("#45B7D1"), Color.web("#96CEB4"),
        Color.web("#FFEAA7"), Color.web("#DDA15E"),
        Color.web("#A29BFE"), Color.web("#FD79A8")
    };

    @Override
    public void initialize(URL location, ResourceBundle resources) {
        strategyComboBox.getItems().addAll(
            MemoryManager.AllocationStrategy.FIRST_FIT,
            MemoryManager.AllocationStrategy.BEST_FIT
        );
        strategyComboBox.setValue(MemoryManager.AllocationStrategy.FIRST_FIT);

        totalMemorySpinner.setValueFactory(
            new SpinnerValueFactory.IntegerSpinnerValueFactory(100, 1_000_000, 1000, 100)
        );

        deallocateProcessButton.setDisable(true);

        initializeMemoryButton.setOnAction(e -> initializeMemory());
        addHoleButton.setOnAction(e -> addHoleInput());
        applyHolesButton.setOnAction(e -> applyInitialHoles());
        addSegmentButton.setOnAction(e -> addSegmentInput());
        allocateProcessButton.setOnAction(e -> allocateProcess());
        deallocateProcessButton.setOnAction(e -> deallocateSelectedProcess());

        processListView.setOnMouseClicked(e -> updateDeallocateButton());
    }

    // -------------------------------------------------------------------------
    // Memory initialisation (2-step)
    // -------------------------------------------------------------------------

    /** Step 1: set total size */
    private void initializeMemory() {
        int total = totalMemorySpinner.getValue();
        memoryManager = new MemoryManager(total);

        holeInputs.clear();
        initialHolesContainer.getChildren().clear();
        segmentInputs.clear();
        segmentsInputContainer.getChildren().clear();
        holesListView.getItems().clear();
        processListView.getItems().clear();
        reportTextArea.clear();

        // Default 3 blank hole rows (matches assignment H1/H2/H3)
        addHoleInput();
        addHoleInput();
        addHoleInput();

        showAlert("Memory Initialized",
            "Total memory set to " + total + " K.\n" +
            "Fill in the initial holes and click \"Apply Holes\".");
    }

    /** Step 2: apply the custom holes */
    private void applyInitialHoles() {
        if (memoryManager == null) { showAlert("Error", "Initialize memory first."); return; }

        memoryManager = new MemoryManager(memoryManager.getTotalMemory());

        for (HoleInput hi : holeInputs) {
            int size = hi.getSize();
            if (size <= 0) continue;
            try {
                memoryManager.addInitialHole(hi.getStart(), size);
            } catch (IllegalArgumentException ex) {
                showAlert("Error", ex.getMessage());
                return;
            }
        }

        segmentInputs.clear();
        segmentsInputContainer.getChildren().clear();
        addSegmentInput();

        updateHolesList();
        drawMemoryLayout();
        updateReport();

        showAlert("Holes Applied", "Initial holes set. You may now allocate processes.");
    }

    // -------------------------------------------------------------------------
    // Hole input rows
    // -------------------------------------------------------------------------

    private void addHoleInput() {
        HoleInput hi = new HoleInput(holeInputs.size() + 1);
        holeInputs.add(hi);
        initialHolesContainer.getChildren().add(hi.getNode());
    }

    // -------------------------------------------------------------------------
    // Process allocation
    // -------------------------------------------------------------------------

    private void addSegmentInput() {
        if (memoryManager == null) { showAlert("Error", "Initialize memory first."); return; }
        SegmentInput si = new SegmentInput();
        segmentInputs.add(si);
        segmentsInputContainer.getChildren().add(si.getNode());
    }

    private void allocateProcess() {
        if (memoryManager == null) { showAlert("Error", "Initialize memory first."); return; }

        String pid = processIdField.getText().trim();
        if (pid.isEmpty())             { showAlert("Error", "Enter a Process ID."); return; }
        if (segmentInputs.isEmpty())   { showAlert("Error", "Add at least one segment."); return; }

        Process process = new Process(pid);
        for (SegmentInput si : segmentInputs) {
            String name = si.getSegmentName();
            int    size = si.getSegmentSize();
            if (name.isEmpty()) { showAlert("Error", "Segment name cannot be empty."); return; }
            if (size <= 0)      { showAlert("Error", "Segment size must be > 0.");     return; }
            process.addSegment(new Segment(name, size));
        }

        MemoryManager.AllocationStrategy strat = strategyComboBox.getValue();
        boolean ok = (strat == MemoryManager.AllocationStrategy.FIRST_FIT)
                   ? memoryManager.allocateProcessFirstFit(process)
                   : memoryManager.allocateProcessBestFit(process);

        if (ok) {
            showAlert("Success", "Process " + pid + " allocated successfully.");
            updateUI();
            clearProcessInput();
        } else {
            showAlert("Allocation Failed",
                "Process " + pid + " could not fit.\n" +
                "(Insufficient contiguous space for one or more segments.)");
        }
    }

    private void deallocateSelectedProcess() {
        Process sel = processListView.getSelectionModel().getSelectedItem();
        if (sel == null) { showAlert("Error", "Select a process to deallocate."); return; }

        if (memoryManager.deallocateProcess(sel.getProcessId())) {
            showAlert("Success", "Process " + sel.getProcessId() + " deallocated.");
            updateUI();
        } else {
            showAlert("Error", "Failed to deallocate process.");
        }
    }

    // -------------------------------------------------------------------------
    // UI updates
    // -------------------------------------------------------------------------

    private void updateUI() {
        updateHolesList();
        updateProcessList();
        updateReport();
        drawMemoryLayout();
    }

    private void updateHolesList() {
        holesListView.getItems().clear();
        for (MemoryHole h : memoryManager.getHoles())
            holesListView.getItems().add(h.toString());
    }

    private void updateProcessList() {
        processListView.getItems().clear();
        for (Process p : memoryManager.getAllocatedProcesses())
            processListView.getItems().add(p);
    }

    private void updateReport() {
        reportTextArea.setText(memoryManager.getMemoryStateReport());
    }

    private void updateDeallocateButton() {
        deallocateProcessButton.setDisable(
            processListView.getSelectionModel().getSelectedItem() == null);
    }

    private void clearProcessInput() {
        processIdField.clear();
        segmentInputs.clear();
        segmentsInputContainer.getChildren().clear();
        addSegmentInput();
    }

    // -------------------------------------------------------------------------
    // Canvas drawing
    // -------------------------------------------------------------------------

    private void drawMemoryLayout() {
        if (memoryManager == null) return;

        GraphicsContext gc = memoryCanvas.getGraphicsContext2D();
        double W     = memoryCanvas.getWidth();
        double H     = CANVAS_HEIGHT;
        double total = memoryManager.getTotalMemory();
        double scale = W / total;

        gc.clearRect(0, 0, W, H);

        // 1. Everything starts as pre-occupied (dark grey)
        gc.setFill(PREALLOCATED_COLOR);
        gc.fillRect(0, 0, W, H);

        // 2. Free holes → light grey
        gc.setFill(UNALLOCATED_COLOR);
        for (MemoryHole hole : memoryManager.getHoles()) {
            gc.fillRect(hole.getStartAddress() * scale, 0, hole.getSize() * scale, H);
        }

        // 3. Allocated segments → process colour
        int ci = 0;
        for (Process p : memoryManager.getAllocatedProcesses()) {
            Color c = PROCESS_COLORS[ci++ % PROCESS_COLORS.length];
            for (Segment seg : p.getSegments()) {
                if (!seg.isAllocated()) continue;
                double x = seg.getStartAddress() * scale;
                double w = seg.getSize() * scale;

                gc.setFill(c);
                gc.fillRect(x, 0, w, H);

                gc.setStroke(Color.BLACK);
                gc.setLineWidth(1.5);
                gc.strokeRect(x, 0, w, H);

                if (w > 20) {
                    gc.setFill(Color.BLACK);
                    gc.setFont(new javafx.scene.text.Font("Monospaced", 9));
                    gc.fillText(p.getProcessId() + "." + seg.getName(), x + 3, H / 2 + 4);
                }
            }
        }

        // 4. Borders on free holes
        gc.setStroke(Color.web("#999"));
        gc.setLineWidth(1);
        for (MemoryHole hole : memoryManager.getHoles()) {
            gc.strokeRect(hole.getStartAddress() * scale, 0, hole.getSize() * scale, H);
        }

        // 5. Address ticks (every 10 % of total)
        gc.setStroke(Color.DARKGRAY);
        gc.setFill(Color.DARKGRAY);
        gc.setLineWidth(1);
        gc.setFont(new javafx.scene.text.Font("Monospaced", 8));
        int step = (int) Math.max(1, total / 10);
        for (int addr = 0; addr <= total; addr += step) {
            double x = addr * scale;
            gc.strokeLine(x, H - 8, x, H);
            gc.fillText(String.valueOf(addr), Math.max(0, x - 8), H - 10);
        }
    }

    private void showAlert(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle(title); a.setHeaderText(null); a.setContentText(msg);
        a.showAndWait();
    }

    // =========================================================================
    // Inner input-row classes
    // =========================================================================

    private static class HoleInput {
        private final HBox container;
        private final Spinner<Integer> startSpinner, sizeSpinner;

        HoleInput(int idx) {
            container = new HBox(8);
            container.setPadding(new Insets(3));
            container.setStyle("-fx-border-color: #ccc; -fx-border-radius: 3;");

            startSpinner = new Spinner<>(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 999_999, 0, 50));
            startSpinner.setPrefWidth(90); startSpinner.setEditable(true);

            sizeSpinner = new Spinner<>(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(0, 999_999, 0, 50));
            sizeSpinner.setPrefWidth(90); sizeSpinner.setEditable(true);

            container.getChildren().addAll(
                new Label("H" + idx + "  Start:"), startSpinner,
                new Label("Size:"), sizeSpinner
            );
        }

        HBox getNode()  { return container; }
        int  getStart() { return startSpinner.getValue(); }
        int  getSize()  { return sizeSpinner.getValue();  }
    }

    private static class SegmentInput {
        private final HBox container;
        private final TextField nameField;
        private final Spinner<Integer> sizeSpinner;

        SegmentInput() {
            container = new HBox(8);
            container.setPadding(new Insets(4));
            container.setStyle("-fx-border-color: #ccc; -fx-border-radius: 3;");

            nameField = new TextField();
            nameField.setPromptText("e.g. Code / Data / Stack");
            nameField.setPrefWidth(160);

            sizeSpinner = new Spinner<>(
                new SpinnerValueFactory.IntegerSpinnerValueFactory(1, 999_999, 50, 10));
            sizeSpinner.setPrefWidth(90); sizeSpinner.setEditable(true);

            container.getChildren().addAll(
                new Label("Name:"), nameField,
                new Label("Size:"), sizeSpinner
            );
        }

        HBox   getNode()        { return container; }
        String getSegmentName() { return nameField.getText().trim(); }
        int    getSegmentSize() {
            try { return sizeSpinner.getValue(); } catch (Exception e) { return 0; }
        }
    }
}