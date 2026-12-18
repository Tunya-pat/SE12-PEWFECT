package com.example.project;

import java.util.Optional;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestWatcher;

/**
 * พิมพ์ผล PASS/FAIL ของแต่ละเทสออกทางคอนโซลตอนรัน mvn test
 * (ใช้กับทุกเทสอัตโนมัติผ่าน junit-platform.properties ไม่ต้องแก้ pom.xml)
 */
public class PassFailPrinter implements TestWatcher {
    private static String name(ExtensionContext context) {
        return context.getRequiredTestClass().getSimpleName() + " > " + context.getRequiredTestMethod().getName();
    }

    @Override
    public void testSuccessful(ExtensionContext context) {
        System.out.println("[PASS] " + name(context));
    }

    @Override
    public void testFailed(ExtensionContext context, Throwable cause) {
        System.out.println("[FAIL] " + name(context) + " : " + cause.getMessage());
    }

    @Override
    public void testAborted(ExtensionContext context, Throwable cause) {
        System.out.println("[SKIP] " + name(context));
    }

    @Override
    public void testDisabled(ExtensionContext context, Optional<String> reason) {
        System.out.println("[SKIP] " + name(context));
    }
}
