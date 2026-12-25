package patchbaymods.gridcontainers;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import bitwig.obf.LJt; // an observable text value (what Bitwig's text fields edit)
import bitwig.obf.foz; // a change listener

/** A settable text value for Bitwig's text field. Listeners are kept but never fired: the field keeps
 *  its own buffer while typing, and an echo would reset it mid-keystroke. The text is read on OK. UI thread. */
final class TextModel implements LJt {
    private final List<foz> listeners = new CopyOnWriteArrayList<>();
    private volatile String value;

    TextModel(String initial) {
        value = initial == null ? "" : initial;
    }

    String text() {
        return value;
    }

    @Override public Object getValue() { return value; }
    @Override public boolean isSettable() { return true; }
    @Override public boolean isObservable() { return true; }
    @Override public void addListener(foz l) { listeners.add(l); }
    @Override public void removeListener(foz l) { listeners.remove(l); }

    @Override
    public void setValue(Object v) {
        value = v == null ? "" : v.toString();
    }
}
