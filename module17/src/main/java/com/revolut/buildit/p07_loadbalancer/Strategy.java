package com.revolut.buildit.p07_loadbalancer;

import java.util.List;

/** Picks an index into the healthy backend list; may be stateful (يحتفظ بحالة بين الاستدعاءات) (round robin (الدور الدائري: كل خادم بدوره)) or not (random). */
public interface Strategy {
    int pick(List<String> healthy);
}
