#!/bin/sh
# Run from the project root (the folder with pom.xml):  sh verify.sh
fail() { echo "FAIL: $1"; exit 1; }
mvn -q clean compile || fail "compile"
echo "PASS: compile"

out=$(printf 'abc\n\n99999999999\n0\n10\n1\n9\n' | java -cp target/classes com.banking.Main) || fail "menu crashed"
for text in "whole number" "cannot be empty" "Invalid choice" "[Create Customer]" "Goodbye."; do
    echo "$out" | grep -qF "$text" || fail "missing: $text"
done
echo "PASS: bad input handled, option 9 exits"

printf '' | java -cp target/classes com.banking.Main >/dev/null || fail "crash on closed input"
echo "PASS: closed input (Ctrl+D) handled"

tmp=$(mktemp -d)
cat > "$tmp/AmountCheck.java" <<'JAVA'
import com.banking.utility.InputUtility;
public class AmountCheck {
    public static void main(String[] args) {
        System.out.println("\nRESULT=" + InputUtility.readBigDecimal(""));
    }
}
JAVA
javac -cp target/classes -d "$tmp" "$tmp/AmountCheck.java" || fail "amount check compile"
printf 'abc\n1e9\n10.999\n100.50\n' | java -cp "target/classes:$tmp" AmountCheck | grep -qx 'RESULT=100.50' || fail "readBigDecimal"
rm -rf "$tmp"
echo "PASS: readBigDecimal rejects bad amounts"
