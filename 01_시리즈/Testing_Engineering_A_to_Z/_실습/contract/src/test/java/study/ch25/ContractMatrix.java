package study.ch25;

import org.junit.platform.engine.*;
import org.junit.platform.launcher.*;
import org.junit.platform.launcher.core.*;

import java.io.*;
import java.util.*;

import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/** API를 바꿀 때마다 소비자 셋의 계약을 돌려 표로 만들어요. */
public class ContractMatrix {
    public static void main(String[] args) {
        var out = System.out;
        for (Change c : Change.values()) {
            System.setProperty("api", c.name());
            var told = new TreeMap<String, String>();
            System.setOut(new PrintStream(OutputStream.nullOutputStream()));
            LauncherFactory.create().execute(LauncherDiscoveryRequestBuilder.request().selectors(selectClass(ProviderTests.class)).build(), new TestExecutionListener() {
                @Override public void executionFinished(TestIdentifier id, TestExecutionResult r) {
                    if (id.isTest()) told.put(id.getDisplayName().split(" - ")[0], r.getStatus() == TestExecutionResult.Status.SUCCESSFUL ? "지킴" : "깨짐");
                }
            });
            System.setOut(out);
            System.out.println(c + ": " + told);
        }
    }
}
