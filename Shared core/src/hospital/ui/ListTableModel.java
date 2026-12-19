package hospital.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

/** A JTable model over any list: each row object becomes one table row. */
public class ListTableModel<T> extends AbstractTableModel {
    private final String[] columns;
    private final Function<T, Object[]> toRow;
    private List<T> rows = new ArrayList<>();

    public ListTableModel(String[] columns, Function<T, Object[]> toRow) {
        this.columns = columns;
        this.toRow = toRow;
    }

    public void setRows(List<T> rows) {
        this.rows = new ArrayList<>(rows);
        fireTableDataChanged();
    }

    public T rowAt(int index) { return index < 0 || index >= rows.size() ? null : rows.get(index); }

    @Override public int getRowCount() { return rows.size(); }
    @Override public int getColumnCount() { return columns.length; }
    @Override public String getColumnName(int col) { return columns[col]; }
    @Override public Object getValueAt(int row, int col) { return toRow.apply(rows.get(row))[col]; }

    @Override
    public Class<?> getColumnClass(int col) {
        if (rows.isEmpty()) return Object.class;
        Object v = getValueAt(0, col);
        return v == null ? Object.class : v.getClass();
    }
}
