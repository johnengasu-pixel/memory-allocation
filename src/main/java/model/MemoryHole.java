package model;

/**
 * Represents a free memory hole (unallocated memory region)
 */
public class MemoryHole {
    private int startAddress;
    private int size;

    public MemoryHole(int startAddress, int size) {
        this.startAddress = startAddress;
        this.size = size;
    }

    public int getStartAddress() {
        return startAddress;
    }

    public void setStartAddress(int startAddress) {
        this.startAddress = startAddress;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public int getEndAddress() {
        return startAddress + size - 1;
    }

    public boolean canFit(int requiredSize) {
        return size >= requiredSize;
    }

    @Override
    public String toString() {
        return String.format("Hole: start=%d, end=%d, size=%d", 
            startAddress, getEndAddress(), size);
    }
}
