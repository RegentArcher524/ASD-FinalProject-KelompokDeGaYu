/**
 * ES234317-Algorithm and Data Structures
 * Semester Ganjil, 2026/2027
 * Group Capstone Project
 * Group #1 - DeGaYu
 * 1 - 5026251164 - Desanda Verdely Yulisar (mrpupperfish)
 * 2 - 5026251050 - Yusuf Adji Pamungkas (Mradjp)
 * 3 - 5026251114 - Galang Dharma Wibisono (RegentArcher524)
 */

package maze;

/** Zero-based coordinates. Records provide value equality for sets and maps. */
public record Cell(int row, int col) {
    public Cell offset(int dr, int dc) {
        return new Cell(row + dr, col + dc);
    }
}
