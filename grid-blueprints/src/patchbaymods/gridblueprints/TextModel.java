package patchbaymods.gridblueprints;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import bitwig.obf.LJt; // an observable text value (what Bitwig's text fields edit)
import bitwig.obf.VGL; // a value-change event: source, old value, new value
import bitwig.obf.foz; // a change listener

/** A settable, observable text value for Bitwig's search field; tells its listeners on every change. UI thread. */
final class TextModel implements LJt {
    private final List<foz> listeners = new CopyOnWriteArrayList<>();
    private volatile String value = "";
    private final Runnable onChange;
    // Tell the field about its own edits? No: the field keeps its own buffer, and an echo resets it mid-keystroke
    // (the search field then selects all; the plain text field loses every other character). Kept for setFromOutside.
    private final boolean echo;

    TextModel(Runnable onChange) {
        this.onChange = onChange;
        this.echo = false; // Bitwig's search field keeps its own text; an echo selects all of it after each key
    }

    /** A model that starts with {@code initial} and tells nobody (a form field, read when the form is saved). */
    TextModel(String initial) {
        this.onChange = () -> {};
        this.echo = false;
        this.value = initial == null ? "" : initial;
    }

    String text() {
        return value;
    }

    @Override public Object getValue() { return value; }
    @Override public boolean isSettable() { return true; }
    @Override public boolean isObservable() { return true; }
    @Override public void addListener(foz l) { listeners.add(l); }
    @Override public void removeListener(foz l) { listeners.remove(l); }

    private void notifyListeners(String old) {
        VGL event = new VGL(this, old, value); // the change, as Bitwig's listeners expect it
        for (foz l : listeners) {
            try {
                l.eventOccurred(event);
            } catch (Throwable t) { // never let a listener's failure reach Bitwig's event thread
                BlueprintsActions.MOD.log("text field listener failed", t);
            }
        }
    }

    /** Sets the text from outside the field (e.g. a Clear button of ours) and tells the field. */
    void setFromOutside(String text) {
        String old = value;
        value = text == null ? "" : text;
        VGL event = new VGL(this, old, value); // the change, as Bitwig's listeners expect it
        for (foz l : listeners) {
            try {
                l.eventOccurred(event);
            } catch (Throwable t) { // never let a listener's failure reach Bitwig's event thread
                BlueprintsActions.MOD.log("search field listener failed", t);
            }
        }
        onChange.run();
    }

    @Override
    public void setValue(Object v) {
        String next = v == null ? "" : v.toString();
        String old = value;
        if (next.equals(old)) return;
        value = next;
        if (echo) notifyListeners(old);
        try {
            onChange.run();
        } catch (Throwable t) {
            BlueprintsActions.MOD.log("search update failed", t);
        }
    }
}
