package com.gmail.heagoo.neweditor;

import static org.junit.Assert.*;
import java.util.List;
import org.junit.Test;

public class SmaliSyntaxFallbackTest {
    private static SyntaxSnapshot parse(String text) {
        return SmaliSyntaxFallback.parse(text, token -> token.id, () -> false, 2048);
    }
    private static void span(String line, String text, int token) {
        List<SyntaxSnapshot.Span> spans = parse(line).lines.get(0).spans;
        assertTrue(text, line.contains(text));
        for (SyntaxSnapshot.Span span : spans) {
            if (span.color == token && text.equals(line.substring(span.start, span.end))) return;
        }
        fail("Missing " + text + " token " + token + " in " + line);
    }

    @Test public void highlightsClassAndFieldModifiersNamesAndTypes() {
        String line = ".field public static final CREATOR:Landroid/os/Parcelable$Creator;";
        span(line, ".field", Token.MARKUP);
        span(line, "public", Token.KEYWORD2);
        span(line, "static", Token.KEYWORD2);
        span(line, "final", Token.KEYWORD2);
        span(line, "CREATOR", Token.LABEL);
        span(line, "Landroid/os/Parcelable$Creator;", Token.LITERAL2);
        span(line, ":", Token.OPERATOR);
    }

    @Test public void highlightsOpcodeRegistersMethodsLabelsAndOperators() {
        String line = "invoke-direct {p0, v12}, Ljava/lang/Object;-><init>(IILjava/lang/String;[Z)V # comment";
        span(line, "invoke-direct", Token.KEYWORD1);
        span(line, "p0", Token.LITERAL3);
        span(line, "v12", Token.LITERAL3);
        span(line, "Ljava/lang/Object;", Token.LITERAL2);
        span(line, "->", Token.OPERATOR);
        span(line, "<init>", Token.FUNCTION);
        span(line, "Ljava/lang/String;", Token.LITERAL2);
        span(line, "[", Token.OPERATOR);
        span(line, "Z", Token.KEYWORD3);
        span(line, "V", Token.KEYWORD3);
        span(line, "# comment", Token.COMMENT1);
        int firstI = line.indexOf("(II") + 1;
        boolean i1 = false, i2 = false;
        for (SyntaxSnapshot.Span s : parse(line).lines.get(0).spans) {
            if (s.color == Token.KEYWORD3 && s.start == firstI) i1 = true;
            if (s.color == Token.KEYWORD3 && s.start == firstI + 1) i2 = true;
        }
        assertTrue("consecutive primitive types", i1 && i2);
        span("    :cond_14", ":cond_14", Token.LABEL);
        span("    goto :cond_14", ":cond_14", Token.LABEL);
    }

    @Test public void highlightsNamesStringsNumbersAndAnnotationsWithoutFalseRegisters() {
        span(".method public final writeToParcel(Landroid/os/Parcel;I)V", "writeToParcel", Token.FUNCTION);
        span("iget-object p2, p0, Lx/Foo;->b:Lgd0;", "b", Token.LABEL);
        span("value = \"quoted # text\"", "value", Token.LABEL);
        span("value = \"quoted # text\"", "\"quoted # text\"", Token.LITERAL1);
        span("const/4 p0, 0x0", "0x0", Token.DIGIT);
        String line = "p0foo = false";
        span(line, "p0foo", Token.LABEL);
        span(line, "false", Token.KEYWORD2);
        span(".field FIELD_NAME:I", "FIELD_NAME", Token.LABEL);
        span(".field FIELD_NAME:I", "I", Token.KEYWORD3);
    }

    @Test(timeout = 5000) public void boundedAndCancelableOnLargeInputs() {
        String many = "invoke-virtual {" + "p0,".repeat(5000) + "}, LFoo;->x()V";
        assertTrue(parse(many).lines.get(0).spans.size() <= 2048);
        assertTrue(SmaliSyntaxFallback.parse(many, t -> t.id, () -> false, 7).lines.get(0).spans.size() <= 7);
        assertNull(SmaliSyntaxFallback.parse(many, t -> t.id, () -> true, 2048));
        String malformed = "L".repeat(1000000);
        assertNotNull(parse(malformed));
    }

    @Test(timeout = 5000) public void repeatedSmaliRowsStayBounded() {
        String line = "invoke-virtual {p0, p1}, Landroid/os/Parcel;->writeStrongBinder(Landroid/os/IBinder;)V";
        for (int i = 0; i < 5000; i++) {
            SyntaxSnapshot result = parse(line);
            assertTrue(result.lines.get(0).spans.size() < 50);
        }
    }

    @Test public void multilineOffsetsAndEmptyFinalLineArePreserved() {
        String text = ".class public Lx;\n\nreturn-void\n";
        SyntaxSnapshot snapshot = parse(text);
        assertEquals(4, snapshot.lines.size());
        assertEquals(text.length(), snapshot.length);
        assertEquals(text.indexOf("return-void"), snapshot.lines.get(2).spans.get(0).start);
        assertTrue(snapshot.lines.get(3).spans.isEmpty());
    }
}
