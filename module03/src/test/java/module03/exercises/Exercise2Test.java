package module03.exercises;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class Exercise2Test {

    @Test
    void compareArrayListAndLinkedList() {
        Exercise2 exercise2 = new Exercise2();

        long arrayListTiming = exercise2.addArrayList();
        long linkedListTiming = exercise2.addLinkedList();

        System.out.println("arrayListTiming: " + arrayListTiming);
        System.out.println("linkedListTiming: " + linkedListTiming);

        Assertions.assertTrue(linkedListTiming > arrayListTiming);

    }
}
