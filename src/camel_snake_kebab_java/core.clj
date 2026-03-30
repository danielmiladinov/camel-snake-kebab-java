(ns camel-snake-kebab-java.core
  "High-performance word case converter. Drop-in replacement for
   camel-snake-kebab.core.

   All standard conversion functions are provided with identical names
   and semantics. Type-preserving functions accept strings, keywords,
   or symbols and return the same type. Type-converting variants always
   return the specified type.

   The :separator keyword option is supported on all functions, matching
   the original camel-snake-kebab API."
  (:require [clojure.string :as str])
  (:import (cskj CaseConverter WordSplitter)
           (java.util.regex Pattern)))

;; ---------------------------------------------------------------
;; Internal helpers
;; ---------------------------------------------------------------

(defn- convert-string
  "Converts a string using the given CaseConverter.
   Handles the optional :separator argument."
  ^String [^CaseConverter converter ^String s opts]
  (if-let [sep (:separator opts)]
    (cond
      (char? sep) (.convert converter s (char sep))
      (string? sep) (.convert converter s ^String sep)
      (instance? Pattern sep) (.convert converter s ^Pattern sep)
      :else (throw (ex-info "Unsupported separator type" {:separator sep})))
    (.convert converter s)))

(defn- alter-name
  "Applies f to the name of x, preserving its type (string, keyword, or symbol).
   Rejects namespaced keywords and symbols, matching original csk behavior."
  [x f]
  (cond
    (string? x) (f x)
    (keyword? x) (do
                   (when (namespace x)
                     (throw (ex-info "Namespaced keywords are not supported" {:input x})))
                   (keyword (f (name x))))
    (symbol? x) (do
                  (when (namespace x)
                    (throw (ex-info "Namespaced symbols are not supported" {:input x})))
                  (symbol (f (name x))))
    :else (throw (ex-info "Unsupported input type" {:input x :type (type x)}))))

;; ---------------------------------------------------------------
;; Type-preserving conversion functions
;;
;; These accept a string, keyword, or symbol and return the same type.
;; Optional :separator keyword argument overrides generic word splitting.
;; ---------------------------------------------------------------

(defn ->PascalCase
  "Converts to PascalCase, preserving input type.
   (->PascalCase \"foo-bar\") => \"FooBar\"
   (->PascalCase :foo_bar)   => :FooBar"
  [s & {:as opts}]
  (alter-name s #(convert-string CaseConverter/PASCAL_CASE % opts)))

(defn ->camelCase
  "Converts to camelCase, preserving input type.
   (->camelCase \"foo-bar\") => \"fooBar\"
   (->camelCase :foo_bar)   => :fooBar"
  [s & {:as opts}]
  (alter-name s #(convert-string CaseConverter/CAMEL_CASE % opts)))

(defn ->SCREAMING_SNAKE_CASE
  "Converts to SCREAMING_SNAKE_CASE, preserving input type.
   (->SCREAMING_SNAKE_CASE \"fooBar\") => \"FOO_BAR\""
  [s & {:as opts}]
  (alter-name s #(convert-string CaseConverter/SCREAMING_SNAKE_CASE % opts)))

(defn ->snake_case
  "Converts to snake_case, preserving input type.
   (->snake_case \"fooBar\") => \"foo_bar\""
  [s & {:as opts}]
  (alter-name s #(convert-string CaseConverter/SNAKE_CASE % opts)))

(defn ->kebab-case
  "Converts to kebab-case, preserving input type.
   (->kebab-case \"fooBar\")  => \"foo-bar\"
   (->kebab-case :object_id) => :object-id"
  [s & {:as opts}]
  (alter-name s #(convert-string CaseConverter/KEBAB_CASE % opts)))

(defn ->Camel_Snake_Case
  "Converts to Camel_Snake_Case, preserving input type.
   (->Camel_Snake_Case \"fooBar\") => \"Foo_Bar\""
  [s & {:as opts}]
  (alter-name s #(convert-string CaseConverter/CAMEL_SNAKE_CASE % opts)))

(defn ->HTTP-Header-Case
  "Converts to HTTP-Header-Case, preserving input type.
   Special HTTP abbreviations (SSL, IP, DNT, etc.) are uppercased.
   (->HTTP-Header-Case \"x-ssl-cipher\") => \"X-SSL-Cipher\""
  [s & {:as opts}]
  (alter-name s #(convert-string CaseConverter/HTTP_HEADER_CASE % opts)))

;; ---------------------------------------------------------------
;; Type-converting functions: -> Keyword
;; ---------------------------------------------------------------

(defn ->PascalCaseKeyword
  "Converts to PascalCase keyword.
   (->PascalCaseKeyword 'foo-bar) => :FooBar"
  [s & {:as opts}]
  (keyword (convert-string CaseConverter/PASCAL_CASE (name s) opts)))

(defn ->camelCaseKeyword
  "Converts to camelCase keyword.
   (->camelCaseKeyword :foo-bar) => :fooBar"
  [s & {:as opts}]
  (keyword (convert-string CaseConverter/CAMEL_CASE (name s) opts)))

(defn ->SCREAMING_SNAKE_CASE_KEYWORD
  "Converts to SCREAMING_SNAKE_CASE keyword.
   (->SCREAMING_SNAKE_CASE_KEYWORD \"fooBar\") => :FOO_BAR"
  [s & {:as opts}]
  (keyword (convert-string CaseConverter/SCREAMING_SNAKE_CASE (name s) opts)))

(defn ->snake_case_keyword
  "Converts to snake_case keyword.
   (->snake_case_keyword :fooBar) => :foo_bar"
  [s & {:as opts}]
  (keyword (convert-string CaseConverter/SNAKE_CASE (name s) opts)))

(defn ->kebab-case-keyword
  "Converts to kebab-case keyword.
   (->kebab-case-keyword \"objectId\") => :object-id"
  [s & {:as opts}]
  (keyword (convert-string CaseConverter/KEBAB_CASE (name s) opts)))

(defn ->Camel_Snake_Case_Keyword
  "Converts to Camel_Snake_Case keyword.
   (->Camel_Snake_Case_Keyword :foo-bar) => :Foo_Bar"
  [s & {:as opts}]
  (keyword (convert-string CaseConverter/CAMEL_SNAKE_CASE (name s) opts)))

(defn ->HTTP-Header-Case-Keyword
  "Converts to HTTP-Header-Case keyword.
   (->HTTP-Header-Case-Keyword :x-ssl-cipher) => :X-SSL-Cipher"
  [s & {:as opts}]
  (keyword (convert-string CaseConverter/HTTP_HEADER_CASE (name s) opts)))

;; ---------------------------------------------------------------
;; Type-converting functions: -> String
;; ---------------------------------------------------------------

(defn ->PascalCaseString
  "Converts to PascalCase string.
   (->PascalCaseString :foo-bar) => \"FooBar\""
  [s & {:as opts}]
  (convert-string CaseConverter/PASCAL_CASE (name s) opts))

(defn ->camelCaseString
  "Converts to camelCase string.
   (->camelCaseString :foo-bar) => \"fooBar\""
  [s & {:as opts}]
  (convert-string CaseConverter/CAMEL_CASE (name s) opts))

(defn ->SCREAMING_SNAKE_CASE_STRING
  "Converts to SCREAMING_SNAKE_CASE string.
   (->SCREAMING_SNAKE_CASE_STRING :foo-bar) => \"FOO_BAR\""
  [s & {:as opts}]
  (convert-string CaseConverter/SCREAMING_SNAKE_CASE (name s) opts))

(defn ->snake_case_string
  "Converts to snake_case string.
   (->snake_case_string :fooBar) => \"foo_bar\""
  [s & {:as opts}]
  (convert-string CaseConverter/SNAKE_CASE (name s) opts))

(defn ->kebab-case-string
  "Converts to kebab-case string.
   (->kebab-case-string :objectId) => \"object-id\""
  [s & {:as opts}]
  (convert-string CaseConverter/KEBAB_CASE (name s) opts))

(defn ->Camel_Snake_Case_String
  "Converts to Camel_Snake_Case string.
   (->Camel_Snake_Case_String :foo-bar) => \"Foo_Bar\""
  [s & {:as opts}]
  (convert-string CaseConverter/CAMEL_SNAKE_CASE (name s) opts))

(defn ->HTTP-Header-Case-String
  "Converts to HTTP-Header-Case string.
   (->HTTP-Header-Case-String :x-ssl-cipher) => \"X-SSL-Cipher\""
  [s & {:as opts}]
  (convert-string CaseConverter/HTTP_HEADER_CASE (name s) opts))

;; ---------------------------------------------------------------
;; Type-converting functions: -> Symbol
;; ---------------------------------------------------------------

(defn ->PascalCaseSymbol
  "Converts to PascalCase symbol.
   (->PascalCaseSymbol :foo-bar) => 'FooBar"
  [s & {:as opts}]
  (symbol (convert-string CaseConverter/PASCAL_CASE (name s) opts)))

(defn ->camelCaseSymbol
  "Converts to camelCase symbol.
   (->camelCaseSymbol :foo-bar) => 'fooBar"
  [s & {:as opts}]
  (symbol (convert-string CaseConverter/CAMEL_CASE (name s) opts)))

(defn ->SCREAMING_SNAKE_CASE_SYMBOL
  "Converts to SCREAMING_SNAKE_CASE symbol.
   (->SCREAMING_SNAKE_CASE_SYMBOL :foo-bar) => 'FOO_BAR"
  [s & {:as opts}]
  (symbol (convert-string CaseConverter/SCREAMING_SNAKE_CASE (name s) opts)))

(defn ->snake_case_symbol
  "Converts to snake_case symbol.
   (->snake_case_symbol :foo-bar) => 'foo_bar"
  [s & {:as opts}]
  (symbol (convert-string CaseConverter/SNAKE_CASE (name s) opts)))

(defn ->kebab-case-symbol
  "Converts to kebab-case symbol.
   (->kebab-case-symbol \"fooBar\") => 'foo-bar"
  [s & {:as opts}]
  (symbol (convert-string CaseConverter/KEBAB_CASE (name s) opts)))

(defn ->Camel_Snake_Case_Symbol
  "Converts to Camel_Snake_Case symbol.
   (->Camel_Snake_Case_Symbol :foo-bar) => 'Foo_Bar"
  [s & {:as opts}]
  (symbol (convert-string CaseConverter/CAMEL_SNAKE_CASE (name s) opts)))

(defn ->HTTP-Header-Case-Symbol
  "Converts to HTTP-Header-Case symbol.
   (->HTTP-Header-Case-Symbol :x-ssl-cipher) => 'X-SSL-Cipher"
  [s & {:as opts}]
  (symbol (convert-string CaseConverter/HTTP_HEADER_CASE (name s) opts)))

;; ---------------------------------------------------------------
;; Custom conversion (matches original csk/convert-case signature)
;; ---------------------------------------------------------------

(defn convert-case
  "Converts the case of a string according to the rule for the first
   word, remaining words, and the separator. Matches the signature of
   camel-snake-kebab.core/convert-case exactly.

   (convert-case str/capitalize str/capitalize “ ” “foo-bar”)
   => “Foo Bar”

   Supports the optional :separator keyword argument for custom word splitting."
  [first-fn rest-fn sep s & {:keys [separator]}]
  (let [words (if separator
                (cond
                  (char? separator) (str/split s (re-pattern (Pattern/quote (str separator))))
                  (string? separator) (str/split s (re-pattern (Pattern/quote separator)))
                  (instance? Pattern separator) (str/split s separator)
                  :else (throw (ex-info "Unsupported separator type" {:separator separator})))
                (vec (WordSplitter/genericSplit s)))]
    (if-let [[first-word & rest-words] (seq (remove str/blank? words))]
      (str/join sep (cons (first-fn first-word) (map rest-fn rest-words)))
      "")))
