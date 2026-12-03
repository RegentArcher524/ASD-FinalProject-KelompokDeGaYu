package maze;

/** Zero-based coordinates. Records provide value equality for sets and maps. */
public record Cell(int row, int col) {
    public Cell offset(int dr, int dc) {
        return new Cell(row + dr, col + dc);
    }
}
