package model;

/**
 * Represents a memory segment within a process
 */
public class Segment {
    private String name;
    private int size;
    private int startAddress;
    private boolean allocated;

    public Segment(String name, int size) {
        this.name = name;
        this.size = size;
        this.startAddress = -1;
        this.allocated = false;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public int getStartAddress() {
        return startAddress;
    }

    public void setStartAddress(int startAddress) {
        this.startAddress = startAddress;
    }

    public boolean isAllocated() {
        return allocated;
    }

    public void setAllocated(boolean allocated) {
        this.allocated = allocated;
    }

    public int getEndAddress() {
        if (startAddress == -1) return -1;
        return startAddress + size - 1;
    }

    @Override
    public String toString() {
        return String.format("%s: size=%d, start=%d, end=%d", 
            name, size, startAddress, getEndAddress());
    }
}
