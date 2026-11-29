package module01.p07_solid.isp.good;

/**
 * Role interface for end-of-day (نهاية يوم العمل المصرفي حيث تُغلق الأرصدة وتُجرى التسويات) batch settlement (التسوية النهائية لتحويل الأموال بين البنوك).
 */
public interface Settler {
    void settleBatch();
}
