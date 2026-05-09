package model;
 
import model.Process;
import model.Segment;
import java.util.*;
 
/**
 * Memory Manager implementing First-Fit and Best-Fit allocation algorithms
 */
public class MemoryManager {
    public enum AllocationStrategy {
        FIRST_FIT("First Fit"),
        BEST_FIT("Best Fit");
 
        private final String displayName;
 
        AllocationStrategy(String displayName) {
            this.displayName = displayName;
        }
 
        public String getDisplayName() {
            return displayName;
        }
    }
 
    private int totalMemory;
    private List<MemoryHole> holes;
    private List<Process> allocatedProcesses;
 
    /**
     * Constructor: starts with NO free memory.
     * Call addInitialHole() to set up the initial holes as specified by the user.
     */
    public MemoryManager(int totalMemory) {
        this.totalMemory = totalMemory;
        this.holes = new ArrayList<>();
        this.allocatedProcesses = new ArrayList<>();
        // No default hole — user must add initial holes explicitly
    }
 
    /**
     * Add an initial hole (free region) at a specific address.
     * Used to set up the initial memory layout as required by the assignment.
     */
    public void addInitialHole(int startAddress, int size) {
        if (startAddress < 0 || startAddress + size > totalMemory) {
            throw new IllegalArgumentException(
                "Hole [" + startAddress + ", size=" + size + "] exceeds total memory " + totalMemory);
        }
        holes.add(new MemoryHole(startAddress, size));
        holes.sort(Comparator.comparingInt(MemoryHole::getStartAddress));
    }
 
    public int getTotalMemory() {
        return totalMemory;
    }
 
    public List<MemoryHole> getHoles() {
        return new ArrayList<>(holes);
    }
 
    public List<Process> getAllocatedProcesses() {
        return new ArrayList<>(allocatedProcesses);
    }
 
    /**
     * Allocate a process using First-Fit strategy
     */
    public boolean allocateProcessFirstFit(Process process) {
        return allocateProcess(process, AllocationStrategy.FIRST_FIT);
    }
 
    /**
     * Allocate a process using Best-Fit strategy
     */
    public boolean allocateProcessBestFit(Process process) {
        return allocateProcess(process, AllocationStrategy.BEST_FIT);
    }
 
    /**
     * Core allocation method.
     * Each segment is placed independently into a suitable hole.
     * The hole is immediately shrunk after each segment placement so subsequent
     * segments in the same process cannot overlap with already-used space.
     */
    private boolean allocateProcess(Process process, AllocationStrategy strategy) {
        List<Segment> segments = process.getSegments();
 
        // Track rollback info: for each segment we record which hole was used
        // and how the hole looked BEFORE we shrunk it.
        List<MemoryHole> originalHoles = new ArrayList<>();   // snapshot before shrink
        List<Integer>    allocatedAddresses = new ArrayList<>();
        List<MemoryHole> affectedHoles = new ArrayList<>();   // hole objects that were shrunk/removed
 
        for (Segment seg : segments) {
            int size = seg.getSize();
            MemoryHole chosen = (strategy == AllocationStrategy.FIRST_FIT)
                    ? findFirstFit(size)
                    : findBestFit(size);
 
            if (chosen == null) {
                // Rollback: restore all holes we already shrunk/removed
                rollbackAllocation(affectedHoles, originalHoles);
                return false;
            }
 
            // Record state before modification for rollback
            originalHoles.add(new MemoryHole(chosen.getStartAddress(), chosen.getSize()));
            affectedHoles.add(chosen);
            allocatedAddresses.add(chosen.getStartAddress());
 
            // Shrink the hole immediately so the next segment cannot overlap
            int remaining = chosen.getSize() - size;
            if (remaining == 0) {
                holes.remove(chosen);
            } else {
                chosen.setStartAddress(chosen.getStartAddress() + size);
                chosen.setSize(remaining);
            }
        }
 
        // Commit: assign addresses to segments
        for (int i = 0; i < segments.size(); i++) {
            Segment seg = segments.get(i);
            seg.setStartAddress(allocatedAddresses.get(i));
            seg.setAllocated(true);
        }
 
        process.setAllocated(true);
        allocatedProcesses.add(process);
        mergeHoles(); // tidy up after allocation
        return true;
    }
 
    /**
     * First-Fit: return the first hole large enough for 'size'
     */
    private MemoryHole findFirstFit(int size) {
        for (MemoryHole hole : holes) {
            if (hole.canFit(size)) {
                return hole;
            }
        }
        return null;
    }
 
    /**
     * Best-Fit: return the smallest hole that is still large enough for 'size'
     */
    private MemoryHole findBestFit(int size) {
        MemoryHole best = null;
        for (MemoryHole hole : holes) {
            if (hole.canFit(size)) {
                if (best == null || hole.getSize() < best.getSize()) {
                    best = hole;
                }
            }
        }
        return best;
    }
 
    /**
     * Rollback: undo partial allocation by restoring each affected hole
     * to the size it had before we started shrinking it.
     */
    private void rollbackAllocation(List<MemoryHole> affectedHoles,
                                    List<MemoryHole> originalHoles) {
        for (int i = 0; i < affectedHoles.size(); i++) {
            MemoryHole affected  = affectedHoles.get(i);
            MemoryHole original  = originalHoles.get(i);
 
            if (holes.contains(affected)) {
                // Hole was shrunk — restore original size & address
                affected.setStartAddress(original.getStartAddress());
                affected.setSize(original.getSize());
            } else {
                // Hole was fully removed — add it back
                holes.add(new MemoryHole(original.getStartAddress(), original.getSize()));
            }
        }
        mergeHoles();
    }
 
    /**
     * Deallocate a process: return each segment's memory as a new hole,
     * then merge adjacent holes.
     */
    public boolean deallocateProcess(String processId) {
        Process toRemove = null;
        for (Process p : allocatedProcesses) {
            if (p.getProcessId().equals(processId)) {
                toRemove = p;
                break;
            }
        }
        if (toRemove == null) return false;
 
        for (Segment seg : toRemove.getSegments()) {
            holes.add(new MemoryHole(seg.getStartAddress(), seg.getSize()));
            seg.setAllocated(false);
            seg.setStartAddress(-1);
        }
 
        toRemove.setAllocated(false);
        allocatedProcesses.remove(toRemove);
        mergeHoles();
        return true;
    }
 
    /**
     * Sort holes by address and merge any that are contiguous.
     */
    private void mergeHoles() {
        if (holes.size() <= 1) return;
 
        holes.sort(Comparator.comparingInt(MemoryHole::getStartAddress));
 
        List<MemoryHole> merged = new ArrayList<>();
        MemoryHole current = holes.get(0);
 
        for (int i = 1; i < holes.size(); i++) {
            MemoryHole next = holes.get(i);
            if (current.getEndAddress() + 1 == next.getStartAddress()) {
                current = new MemoryHole(current.getStartAddress(),
                        current.getSize() + next.getSize());
            } else {
                merged.add(current);
                current = next;
            }
        }
        merged.add(current);
        holes = merged;
    }
 
    /**
     * Build a detailed memory state report including a segment table per process.
     */
    public String getMemoryStateReport() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== MEMORY STATE REPORT ===\n");
        sb.append(String.format("Total Memory: %d K\n\n", totalMemory));
 
        sb.append("--- SEGMENT TABLES (Allocated Processes) ---\n");
        if (allocatedProcesses.isEmpty()) {
            sb.append("  (none)\n");
        }
        for (Process p : allocatedProcesses) {
            sb.append(String.format("Process %s  (total size: %d K)\n",
                    p.getProcessId(), p.getTotalSize()));
            sb.append(String.format("  %-10s %-10s %-10s %-10s\n",
                    "Segment", "Base", "Limit", "Size"));
            sb.append("  " + "-".repeat(44) + "\n");
            for (Segment seg : p.getSegments()) {
                sb.append(String.format("  %-10s %-10d %-10d %-10d\n",
                        seg.getName(),
                        seg.getStartAddress(),
                        seg.getEndAddress(),
                        seg.getSize()));
            }
            sb.append("\n");
        }
 
        sb.append("--- FREE HOLES ---\n");
        if (holes.isEmpty()) {
            sb.append("  (none)\n");
        }
        for (MemoryHole hole : holes) {
            sb.append(String.format("  [%d – %d]  size = %d K\n",
                    hole.getStartAddress(), hole.getEndAddress(), hole.getSize()));
        }
 
        return sb.toString();
    }
}
 