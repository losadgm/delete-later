package ips103.app.service;

/**
 * Command whose read/check/write sequence needs an exclusive writer reservation.
 * SQL executors acquire it before executing any business reads. Commands must
 * perform all their database work through the supplied unit of work.
 *
 * @param <T> result type.
 */
public interface WriteCommand<T> extends Command<T> {
}
