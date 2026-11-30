package ips103.app.presentation.swing.core;

import java.util.ArrayList;
import java.util.List;

/**
 * Estado de una ventana que avisa cuando cambia.
 *
 * <p>
 * El modelo de una vista no conoce la vista: guarda lo que hay que enseñar y, cada
 * vez que cambia, avisa a quien se haya suscrito. La vista se suscribe al
 * construirse y vuelve a pintarse; el controlador cambia el modelo y no sabe que
 * hay una ventana detras.
 *
 * <p>
 * Existe para que cada modelo no repita la misma lista de oyentes y los mismos dos
 * metodos. No guarda datos ni decide nada: solo el mecanismo de aviso.
 */
public abstract class ObservableViewModel {

    private final List<Runnable> listeners = new ArrayList<>();

    /**
     * Anade una accion que se ejecutara cada vez que cambie el modelo.
     *
     * @param listener accion que repinta la vista.
     */
    public void addListener(Runnable listener) {
        assert listener != null : "the listener cannot be null";
        listeners.add(listener);
    }

    /** Avisa a todos los oyentes de que el modelo ha cambiado. */
    protected void notifyListeners() {
        listeners.forEach(Runnable::run);
    }
}
