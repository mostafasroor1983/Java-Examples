package module05.p01_classes;

/**
 * Account whose id is typed {@code TypedId<Account>}: the type parameter is a phantom type (نوع شبحي: يُستخدم وقت
 * الترجمة فقط للتمييز ولا يحمل بيانات), so an account id cannot be passed where a wallet id is expected.
 */
public record Account(TypedId<Account> id, String iban) {
}
