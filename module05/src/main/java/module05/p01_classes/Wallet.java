package module05.p01_classes;

/**
 * Wallet with a {@code TypedId<Wallet>} id; mixing it up with an account id is a compile error, not a production bug.
 */
public record Wallet(TypedId<Wallet> id, String currency) {
}
