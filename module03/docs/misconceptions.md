# Module 03: collections misconceptions

Code: `module03.p13_misconceptions`. Proof: `MisconceptionsTest`.

| # | The intuition | What actually happens | Rule |
|---|---|---|---|
| 1 | I can remove inside a for-each loop | `ConcurrentModificationException`, or skipped elements with an index loop | `removeIf` / `Iterator.remove` |
| 2 | `List.of`/`Arrays.asList` are normal lists | `add` throws; `asList` writes through to the array | Copy before modifying |
| 3 | `list.remove(x)` removes the value x | On `List<Integer>` it removes by index | `remove(Integer.valueOf(x))` |
| 4 | `HashMap` keeps insertion order | Order follows hashes and can change | `LinkedHashMap` / `TreeMap` |
| 5 | `TreeSet` uses `equals` for duplicates | Same-amount payments are dropped | Comparator with a unique tie-breaker |
| 6 | Iterating a `PriorityQueue` is sorted | Only the head is ordered | `poll()` in a loop |

---

## 1. "I can remove from a list inside a for-each loop"

**Why the intuition fails.** for-each is syntax for an `Iterator`. The list keeps a modification counter
(`modCount`). When you call `list.remove` directly, the iterator notices on the next `next()` and throws.
The "fix" of an index loop is worse because it fails silently. After removing index `i`, the next
element moves into `i` and the loop's `i++` skips it.

```java
for (int i = 0; i < l.size(); i++) if (l.get(i) < 0) l.remove(i);   // [10,-5,-6,20] -> [10,-6,20]
```

**Fix.** `list.removeIf(a -> a < 0);`. It is one pass, O(n) on `ArrayList`, and it can't skip anything.
Code: `M01RemoveWhileIterating`.

## 2. "Arrays.asList and List.of give me a normal list"

| Factory | `add`/`remove` | `set` | Nulls | Linked to source? |
|---|---|---|---|---|
| `new ArrayList<>(c)` | yes | yes | yes | no (copy) |
| `Arrays.asList(arr)` | **throws** | yes, **writes into `arr`** | yes | yes (view) |
| `List.of(...)` / `List.copyOf` | **throws** | **throws** | **throws NPE** | no |
| `stream.toList()` | **throws** | **throws** | yes | no |
| `Collections.unmodifiableList(l)` | **throws** | **throws** | yes | yes (read-only view) |

**Fix.** A method that needs to change a list it received copies it first: `new ArrayList<>(input)`.
Code: `M02FixedSizeLists`.

## 3. "list.remove(x) removes the value x"

**Why the intuition fails.** Overload resolution picks the method that needs no boxing (تغليف القيم الأولية في كائنات وفكها) first, and
`remove(int index)` beats `remove(Object)`.

```java
List<Integer> ids = new ArrayList<>(List.of(7, 1, 3, 9));
ids.remove(2);                    // removes index 2 (the 3), not the id 2
ids.remove(Integer.valueOf(9));   // removes the value 9
```

Code: `M03RemoveIntVsObject`.

## 4. "HashMap returns entries in insertion order"

**Why the intuition fails.** Iteration walks the bucket (خانة في جدول التجزئة) array, so the order is set by the hashes. It often
*looks* stable in small tests, which is why the bug reaches production. A resize, more data or a new JDK
can reorder everything.

**Fix.** Use `LinkedHashMap` (insertion order, or access order for an LRU) or `TreeMap` (sorted).
For reports, sort explicitly. Code: `M04HashMapOrder`.

## 5. "TreeSet / TreeMap use equals to detect duplicates"

**Why the intuition fails.** Sorted collections never call `equals`. `compare(a, b) == 0` *means* "same
element". With `comparing(Payment::amount)`, two different payments of 100.00 collide, and `add` returns
`false` for the second one.

**Fix.** Always end a comparator with a unique key:
`comparing(Payment::amount).thenComparing(Payment::id)`. Code: `M05ComparatorDefinesEquality`.

## 6. "Iterating a PriorityQueue gives priority order"

**Why the intuition fails.** A heap (الكومة) only guarantees `parent <= children`. The head is the minimum, and the
rest of the array is only partly ordered. `for (x : pq)`, `pq.toString()` and `pq.stream()` show that
array layout.

**Fix.** Call `poll()` until the queue is empty (this removes the elements), or copy it into a list and sort.
Code: `M06PriorityQueueIteration`.

---

## Hard topics, made simple

- **Big-O is not the whole story.** `LinkedList` insertion is O(1) only once you already hold the node, and
  finding the position is O(n) pointer-chasing with poor CPU cache use. `ArrayList`/`ArrayDeque` win almost always.
- **HashMap in three facts.** The bucket index is `hash ^ (hash >>> 16)` masked by `capacity - 1`. A bucket
  turns into a red-black tree (شجرة حمراء-سوداء متوازنة) at 8 entries (when capacity ≥ 64). The table doubles when
  `size > capacity × 0.75`. Pre-size with `HashMap.newHashMap(n)` (Java 19+) when you know `n`.
- **Fail-fast (فشل سريع: الإبلاغ عن الخطأ فوراً) is best effort.** A `ConcurrentModificationException` is a bug detector, not a concurrency
  control. With threads you may get corruption and no exception at all, so use module04 collections.

## Module takeaway

Each collection makes specific **promises** (order, uniqueness, mutability, complexity). Pick the collection
whose promises match your requirement, and don't rely on behaviour it doesn't promise.
