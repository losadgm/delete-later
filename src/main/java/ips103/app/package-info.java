/**
 * Project with a layered (n-tier) architecture.
 *
 * <p>
 * Layers, from the inside out:
 * <ul>
 * <li>{@code domain}: entities and value objects, with no dependencies on
 * other layers.</li>
 * <li>{@code service}: the use cases ({@code EmployeeService}, implemented by
 * {@code EmployeeServiceImpl}) and the data access contracts in
 * {@code service.data}: {@code CommandExecutor}, {@code UnitOfWork},
 * {@code Employees} and {@code Schedules}, plus the failure
 * contracts {@code BusinessException} and {@code UnexpectedException}.</li>
 * <li>{@code persistence}: the SQL implementation of the data access contracts
 * ({@code SqlUnitOfWork}, the {@code Sql*} repositories, {@code Database} and
 * the Table Data Gateways in {@code gateway}).</li>
 * <li>{@code presentation}: the entry points: {@code Main} (console) and
 * {@code swing} (MVC window with FlatLaf and MigLayout).</li>
 * <li>{@code CompositionRoot}: wires the service layer to the persistence
 * layer.</li>
 * </ul>
 */
package ips103.app;
