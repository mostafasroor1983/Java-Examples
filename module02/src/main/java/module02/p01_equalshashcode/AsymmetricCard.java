package module02.p01_equalshashcode;

/**
 * BAD: uses instanceof against a subclass-friendly type but compares a subclass field only on one side,
 * breaking symmetry: a.equals(b) != b.equals(a).
 *
 * <p><b>APIs to know:</b>
 * <ul>
 *   <li>{@code instanceof Type t} (Java 16): tests and casts in one step; {@code t} is only in scope where the test is true.</li>
 * </ul>
 */
public class AsymmetricCard {
    protected final String pan;

    public AsymmetricCard(String pan) {
        this.pan = pan;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof AsymmetricCard x)) return false;
        return pan.equals(x.pan);
    }

    @Override
    public int hashCode() {
        return pan.hashCode();
    }

    public static class SchemeCard extends AsymmetricCard {
        private final String scheme;

        public SchemeCard(String pan, String scheme) {
            super(pan);
            this.scheme = scheme;
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof SchemeCard other)) return false;
            return pan.equals(other.pan) && scheme.equals(other.scheme);
        }

        @Override
        public int hashCode() {
            return 31 * pan.hashCode() + scheme.hashCode();
        }
    }
}
