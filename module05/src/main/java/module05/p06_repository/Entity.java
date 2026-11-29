package module05.p06_repository;

/**
 * Anything with an identity of type {@code ID}. The bound {@code Repository<T extends Entity<ID>, ID>} lets the
 * repository read the id without reflection (الانعكاس: فحص الأصناف واستدعاؤها وقت التشغيل).
 */
public interface Entity<ID> {
    ID id();
}
