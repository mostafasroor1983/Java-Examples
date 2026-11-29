package module03.exercises;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

public class Exercise2 {
    static final int count = 1_00_000_000;

    public long addArrayList() {
        long start = System.currentTimeMillis();

        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add(i);
        }

        return System.currentTimeMillis() - start;
    }

    public long addLinkedList() {
        long start = System.currentTimeMillis();

        List<Integer> list = new LinkedList<>();
        for (int i = 0; i < count; i++) {
            list.add(0, i);
        }

        return System.currentTimeMillis() - start;
    }

}
