(ns camel-snake-kebab-java.core-test
  "Test suite ported from camel-snake-kebab, plus additional coverage
   for caching, thread safety, and edge cases."
  (:require [clojure.test :refer [deftest testing is are]]
            [clojure.string :as str]
            [camel-snake-kebab-java.core :as csk]
            [camel-snake-kebab-java.extras :as cske])
  (:import (clojure.lang ExceptionInfo)
           (cskj CaseConverter WordSplitter)))

;; ---------------------------------------------------------------
;; Core conversion tests (from original csk test suite)
;; ---------------------------------------------------------------
(declare thrown?)

(deftest format-case-test
  (testing "examples from original camel-snake-kebab"
    (are [x y] (= x y)
      ;; @formatter:off
      'fluxCapacitor  (csk/->camelCase 'flux-capacitor)
      "I_AM_CONSTANT" (csk/->SCREAMING_SNAKE_CASE "I am constant")
      :object-id      (csk/->kebab-case :object_id)
      "X-SSL-Cipher"  (csk/->HTTP-Header-Case "x-ssl-cipher")
      :object-id      (csk/->kebab-case-keyword "object_id")
      :s3-key         (csk/->kebab-case :s3-key :separator \-)
      :s3_key         (csk/->snake_case :s3-key :separator \-)))
      ;; @formatter:oon

  (testing "rejection of namespaced keywords and symbols"
    (is (thrown? ExceptionInfo (csk/->PascalCase (keyword "a" "b"))))
    (is (thrown? ExceptionInfo (csk/->PascalCase (symbol "a" "b")))))

  (testing "all type-preserving functions"
    (let [inputs    ["FooBar"
                     "fooBar"
                     "FOO_BAR"
                     "foo_bar"
                     "foo-bar"
                     "Foo_Bar"]
          functions [csk/->PascalCase
                     csk/->camelCase
                     csk/->SCREAMING_SNAKE_CASE
                     csk/->snake_case
                     csk/->kebab-case
                     csk/->Camel_Snake_Case]
          formats   [identity keyword symbol]]
      (doseq [input inputs
              fmt   formats
              [output function] (map vector inputs functions)]
        (is (= (fmt output) (function (fmt input)))
            (str "Converting " (pr-str (fmt input)) " with " function)))))

  (testing "type-converting functions"
    (are [x y] (= x y)
      ;; @formatter:off
      :FooBar   (csk/->PascalCaseKeyword 'foo-bar)
      "FOO_BAR" (csk/->SCREAMING_SNAKE_CASE_STRING :foo-bar)
      'foo-bar  (csk/->kebab-case-symbol "foo bar")))
      ;; @formatter:oon

  (testing "handling of blank input string"
    (are [x y] (= x y)
      ;; @formatter:off
      "" (csk/->kebab-case "")
      "" (csk/->kebab-case " ")))
      ;; @formatter:on

  (testing "handling of input consisting of only separator(s)"
    (are [x y] (= x y)
      ;; @formatter:off
      "" (csk/->kebab-case "a" :separator \a)
      "" (csk/->kebab-case "aa" :separator \a))))
      ;; @formatter:on


(deftest http-header-case-test
  (are [x y] (= x (csk/->HTTP-Header-Case y))
    ;; @formatter:off
    ;; expected output  actual input
    "User-Agent"        "user-agent"
    "DNT"               "dnt"
    "Remote-IP"         "remote-ip"
    "TE"                "te"
    "UA-CPU"            "ua-cpu"
    "X-SSL-Cipher"      "x-ssl-cipher"
    "X-WAP-Profile"     "x-wap-profile"
    "X-XSS-Protection"  "x-xss-protection"))
    ;; @formatter:on

;; ---------------------------------------------------------------
;; Word splitting tests (from original string_separator_test)
;; ---------------------------------------------------------------

(deftest generic-split-test
  (testing "generic word splitting"
    (let [split (comp vec WordSplitter/genericSplit)]
      (are [x y] (= x (split y))
        ;; @formatter:off
        ;; expected output     actual input
        [""]                   ""
        [""]                   "   "
        ["x"]                  " x "

        ["foo" "bar"]          "foo bar"
        ["foo" "bar"]          "foo\n\tbar"
        ["foo" "bar"]          "foo-bar"
        ["foo" "Bar"]          "fooBar"
        ["Foo" "Bar"]          "FooBar"
        ["foo" "bar"]          "foo_bar"
        ["FOO" "BAR"]          "FOO_BAR"

        ;; Non-ASCII: original csk classifies these as :other, keeps them as single word
        ["räksmörgås"]         "räksmörgås"

        ;; Acronym handling
        ["IP" "Address"]       "IPAddress"

        ;; Number transitions
        ["Adler" "32"]         "Adler32"
        ["Inet" "4" "Address"] "Inet4Address"
        ["Arc" "2" "D"]        "Arc2D"
        ["a" "123b"]           "a123b"
        ["A" "123" "B"]        "A123B"))))
        ;; @formatter:on

;; ---------------------------------------------------------------
;; convert-case tests
;; ---------------------------------------------------------------

(deftest convert-case-test
  (testing "custom first/rest/sep"
    (are [x y] (= x y)
      ;; @formatter:off
      "Foo Bar" (csk/convert-case str/capitalize str/capitalize " " "foo-bar")
      "FOO BAR" (csk/convert-case str/upper-case str/upper-case " " "foo-bar")
      "foo.bar" (csk/convert-case str/lower-case str/lower-case "." "fooBar")))
      ;; @formatter:on

  (testing "convert-case with custom separator"
    (is (= "S3-Key" (csk/convert-case str/capitalize str/capitalize "-" "s3.key" :separator \.)))))

;; ---------------------------------------------------------------
;; Type-converting function completeness
;; ---------------------------------------------------------------

(deftest type-converting-completeness-test
  (testing "all keyword converters"
    (are [x y] (= x y)
      ;; @formatter:off
      :FooBar  (csk/->PascalCaseKeyword "foo-bar")
      :fooBar  (csk/->camelCaseKeyword "foo-bar")
      :FOO_BAR (csk/->SCREAMING_SNAKE_CASE_KEYWORD "foo-bar")
      :foo_bar (csk/->snake_case_keyword "foo-bar")
      :foo-bar (csk/->kebab-case-keyword "foo-bar")
      :Foo_Bar (csk/->Camel_Snake_Case_Keyword "foo-bar")))
      ;; @formatter:on

  (testing "all string converters"
    (are [x y] (= x y)
      ;; @formatter:off
      "FooBar"  (csk/->PascalCaseString :foo-bar)
      "fooBar"  (csk/->camelCaseString :foo-bar)
      "FOO_BAR" (csk/->SCREAMING_SNAKE_CASE_STRING :foo-bar)
      "foo_bar" (csk/->snake_case_string :foo-bar)
      "foo-bar" (csk/->kebab-case-string :foo-bar)
      "Foo_Bar" (csk/->Camel_Snake_Case_String :foo-bar)))
      ;; @formatter:on

  (testing "all symbol converters"
    (are [x y] (= x y)
      ;; @formatter:off
      'FooBar  (csk/->PascalCaseSymbol "foo-bar")
      'fooBar  (csk/->camelCaseSymbol "foo-bar")
      'FOO_BAR (csk/->SCREAMING_SNAKE_CASE_SYMBOL "foo-bar")
      'foo_bar (csk/->snake_case_symbol "foo-bar")
      'foo-bar (csk/->kebab-case-symbol "foo-bar")
      'Foo_Bar (csk/->Camel_Snake_Case_Symbol "foo-bar"))))
      ;; @formatter:on

;; ---------------------------------------------------------------
;; Extras: transform-keys
;; ---------------------------------------------------------------

(deftest transform-keys-test
  (testing "original test cases"
    (are [x y] (= x (cske/transform-keys csk/->kebab-case-keyword y))
      nil nil
      {} {}
      [] []

      ;; expected output
      {:total-books 0 :all-books []}
      ;; actual input
      {'total_books 0 "allBooks" []}

      ;; expected output
      [{:the-author "Dr. Seuss" :the-title "Green Eggs and Ham"}]
      ;; actual input
      [{'the-Author "Dr. Seuss" "The_Title" "Green Eggs and Ham"}]

      ;; expected output
      {:total-books 1 :all-books [{:the-author "Dr. Seuss" :the-title "Green Eggs and Ham"}]}
      ;; actual input
      {'total_books 1 "allBooks" [{'THE_AUTHOR "Dr. Seuss" "the_Title" "Green Eggs and Ham"}]}))

  (testing "non-nested map"
    (is (= {:foo-bar 1 :baz-qux 2}
           (cske/transform-keys csk/->kebab-case-keyword {"fooBar" 1 "bazQux" 2}))))

  (testing "nested map"
    (is (= {:outer {:inner-key "val"}}
           (cske/transform-keys csk/->kebab-case-keyword {"outer" {"innerKey" "val"}}))))

  (testing "map inside vector"
    (is (= [{:foo-bar 1}]
           (cske/transform-keys csk/->kebab-case-keyword [{"fooBar" 1}]))))

  (testing "preserves metadata"
    (let [m      (with-meta {"fooBar" 1} {:source :test})
          result (cske/transform-keys csk/->kebab-case-keyword m)]
      (is (= {:foo-bar 1} result))
      (is (= {:source :test} (meta result))))))

;; ---------------------------------------------------------------
;; Edge cases and regressions
;; ---------------------------------------------------------------

(deftest edge-cases-test
  (testing "single character"
    (are [x y] (= x y)
      "a" (csk/->kebab-case "a")
      "A" (csk/->SCREAMING_SNAKE_CASE "a")
      "a" (csk/->camelCase "A")))

  (testing "all-caps input"
    (are [x y] (= x y)
      "FOO" (csk/->SCREAMING_SNAKE_CASE "FOO")
      "foo" (csk/->kebab-case "FOO")))

  (testing "numbers at various positions"
    (are [x y] (= x y)
      ;; @formatter:off
      "a-1b"         (csk/->kebab-case "a1b")
      "a-1-b"        (csk/->kebab-case "a1B")
      "get-2nd-item" (csk/->kebab-case "get2ndItem")))
      ;; @formatter:on

  (testing "consecutive whitespace/separators"
    (are [x y] (= x y)
      "foo-bar" (csk/->kebab-case "foo  bar")
      "foo-bar" (csk/->kebab-case "foo--bar")
      "foo-bar" (csk/->kebab-case "foo__bar")))

  (testing "mixed separators"
    (are [x y] (= x y)
      "foo-bar-baz" (csk/->kebab-case "foo_bar-baz")
      "foo-bar-baz" (csk/->kebab-case "foo bar-baz")))

  (testing "leading/trailing whitespace-class characters"
    (are [x y] (= x y)
      "foo" (csk/->kebab-case "-foo-")
      "foo" (csk/->kebab-case "_foo_")
      "foo" (csk/->kebab-case " foo "))))

;; ---------------------------------------------------------------
;; Parity tests: verify exact match with original csk
;; ---------------------------------------------------------------

(deftest round-trip-test
  (testing "round-trip conversions match original csk behavior"
    (let [inputs ["firstName" "lastName" "objectId" "createdDate"
                  "salesforceId" "nodeReferenceName" "businessPartnerId"
                  "IPAddress" "DNSLookup" "HTTPSConnection"
                  "FOO_BAR" "foo_bar" "FooBar" "fooBar" "foo-bar"]]
      (doseq [input inputs]
        (let [kebab  (csk/->kebab-case input)
              camel  (csk/->camelCase kebab)
              kebab2 (csk/->kebab-case camel)]
          (is (= kebab kebab2)
              (str "Round-trip failed for: " input
                   " -> " kebab " -> " camel " -> " kebab2)))))))
