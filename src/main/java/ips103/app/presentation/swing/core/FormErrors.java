package ips103.app.presentation.swing.core;

import java.util.List;
import java.util.Optional;

import ips103.app.domain.validation.ValidationError;
import ips103.app.domain.validation.ValidationResult;
import ips103.app.service.exceptions.BusinessException;

/**
 * Lo que una ventana necesita saber de un error de negocio para enseñarlo: las
 * reglas que se rompieron y, si no hay reglas, el mensaje suelto.
 *
 * <p>
 * Existe para que una vista no tenga que conocer {@link BusinessException}: el
 * controlador traduce el error del servicio a este dato, y la vista se limita a
 * pintarlo. El tipo de la capa de servicio se queda en la capa que habla con los
 * casos de uso.
 *
 * @param rules   reglas incumplidas, con el campo al que pertenecen.
 * @param message mensaje del error cuando no trae reglas.
 */
public record FormErrors(List<ValidationError> rules, Optional<String> message) {

    /** Valida lo que llega: ni la lista ni el mensaje pueden ser nulos. */
    public FormErrors {
        rules = rules == null ? List.of() : List.copyOf(rules);
        message = message == null ? Optional.empty() : message;
    }

    /**
     * Traduce un error de negocio a lo que una ventana sabe pintar.
     *
     * @param error error del servicio.
     * @return las reglas incumplidas y, si no hay, su mensaje.
     */
    public static FormErrors of(BusinessException error) {
        assert error != null : "the error cannot be null";

        return new FormErrors(
                error.validation().map(ValidationResult::errors).orElse(List.of()),
                Optional.ofNullable(error.getMessage()));
    }

    /** @return true si no hay nada que enseñar. */
    public boolean isEmpty() {
        return rules.isEmpty() && message.isEmpty();
    }
}
