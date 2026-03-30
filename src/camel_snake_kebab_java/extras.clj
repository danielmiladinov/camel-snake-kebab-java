(ns camel-snake-kebab-java.extras
  "Utilities for transforming map keys. Drop-in replacement for
   camel-snake-kebab.extras.")

(defn transform-keys
  "Recursively transforms all map keys in coll with t.

   Drop-in replacement for camel-snake-kebab.extras/transform-keys.
   Uses explicit recursion with update-keys instead of postwalk,
   avoiding per-entry MapEntry destructuring and lazy seq overhead."
  [t coll]
  (letfn [(walk [x]
            (cond
              (map? x)        (update-keys (update-vals x walk) t)
              (vector? x)     (mapv walk x)
              (set? x)        (into #{} (map walk) x)
              (sequential? x) (map walk x)
              :else           x))]
    (walk coll)))
