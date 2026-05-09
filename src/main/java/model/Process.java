package model;

import model.Segment;
import java.util.ArrayList;
import java.util.List;

/**
 * Represents a process with multiple segments
 */
public class Process {
    private String processId;
    private List<Segment> segments;
    private boolean allocated;

    public Process(String processId) {
        this.processId = processId;
        this.segments = new ArrayList<>();
        this.allocated = false;
    }

    public String getProcessId() {
        return processId;
    }

    public void setProcessId(String processId) {
        this.processId = processId;
    }

    public List<Segment> getSegments() {
        return segments;
    }

    public void addSegment(Segment segment) {
        this.segments.add(segment);
    }

    public void removeSegment(Segment segment) {
        this.segments.remove(segment);
    }

    public Segment getSegment(String name) {
        for (Segment seg : segments) {
            if (seg.getName().equals(name)) {
                return seg;
            }
        }
        return null;
    }

    public int getTotalSize() {
        return segments.stream().mapToInt(Segment::getSize).sum();
    }

    public boolean isAllocated() {
        return allocated;
    }

    public void setAllocated(boolean allocated) {
        this.allocated = allocated;
    }

    public boolean areAllSegmentsAllocated() {
        return segments.stream().allMatch(Segment::isAllocated);
    }

    public void deallocate() {
        this.allocated = false;
        for (Segment seg : segments) {
            seg.setAllocated(false);
            seg.setStartAddress(-1);
        }
    }

    @Override
    public String toString() {
        return processId + " (Total Size: " + getTotalSize() + ")";
    }
}
