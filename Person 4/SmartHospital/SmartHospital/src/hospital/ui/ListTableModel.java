package hospital.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.table.AbstractTableModel;

/** One table model for the whole project: give it column names and how to turn an object into a row. */
public class ListTableModel<T> extends AbstractTableModel {
    private final String[] columns;
    private final Function<T, Object[]> toRow;
    private List<T> rows = new ArrayList<>();

    public ListTableModel(String[] columns, Function<T, Object[]> toRow) {
        this.columns = columns;
        this.toRow = toRow;
    }

    public void setRows(List<T> newRows) { rows = new ArrayList<>(newRows); fireTableDataChanged(); }
    public T rowAt(int index) { return rows.get(index); }

    @Override public int getRowCount() { return rows.size(); }
    @Override public int getColumnCount() { return columns.length; }
    @Override public String getColumnName(int c) { return columns[c]; }
    @Override public Object getValueAt(int r, int c) { return toRow.apply(rows.get(r))[c]; }
}
