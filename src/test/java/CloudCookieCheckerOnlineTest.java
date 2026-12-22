import com.github.catvod.utils.CloudCookieChecker;
import com.github.catvod.utils.CloudCookieChecker.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * CloudCookieChecker 联网真实测试。
 *
 * <p>默认不执行（避免污染常规单元测试与 CI）：
 * <pre>
 *   gradlew test --tests CloudCookieCheckerOnlineTest -Dcloud.cookie.online=true
 * </pre>
 *
 * <p>用例分两类：
 * <ul>
 *   <li>失效凭证：写入伪造 cookie/token，真实请求各网盘业务接口，断言结论落到“已失效/无法确认”，
 *       绝不出现“有效”，也不会抛异常；</li>
 *   <li>真实凭证：通过 -Dtest.cookie.quark=... 等传入，断言返回“有效”，未传则自动跳过。</li>
 * </ul>
 *
 * <p>天翼探测会真的走一次账号密码登录，默认不执行；需显式传 -Dtest.tianyi.username / -Dtest.tianyi.password。
 */
@EnabledIfSystemProperty(named = "cloud.cookie.online", matches = "true")
class CloudCookieCheckerOnlineTest {

    @TempDir
    Path tvDir;

    private String oldDir;

    @BeforeEach
    void setUp() {
        oldDir = System.getProperty("catvod.tv.dir");
        System.setProperty("catvod.tv.dir", tvDir.toString());
    }

    @AfterEach
    void tearDown() {
        if (oldDir == null) System.clearProperty("catvod.tv.dir");
        else System.setProperty("catvod.tv.dir", oldDir);
    }

    private void write(String name, String content) throws Exception {
        Files.write(new File(tvDir.toFile(), name).toPath(), content.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * 联网结论只能是“已失效”或“无法确认”，不能误判为有效，也不能是异常文本
     */
    private static void assertRejectedOrUnknown(String text) {
        assertNotNull(text);
        assertFalse(text.contains("有效") && !text.contains("已失效"),
                "失效凭证不应被判为有效：" + text);
        assertTrue(text.contains("已失效") || text.contains("无法确认") || text.contains("未配置"),
                "应给出明确结论：" + text);
        assertFalse(text.contains("检测失败"), "不应抛异常：" + text);
    }

    @Test
    void quarkInvalidCookie() throws Exception {
        write(".quark", "{\"user\":{\"cookie\":\"invalid_cookie=1\"}}");
        assertRejectedOrUnknown(CloudCookieChecker.probe(CloudCookieChecker.QUARK));
    }

    @Test
    void ucInvalidCookie() throws Exception {
        write(".uc", "{\"user\":{\"cookie\":\"invalid_cookie=1\"}}");
        assertRejectedOrUnknown(CloudCookieChecker.probe(CloudCookieChecker.UC));
    }

    @Test
    void pan123InvalidToken() throws Exception {
        write(".pan123", "{\"user\":{\"cookie\":\"invalid-token\"}}");
        assertRejectedOrUnknown(CloudCookieChecker.probe(CloudCookieChecker.PAN123));
    }

    @Test
    void baiduInvalidCookie() throws Exception {
        write(".bd", "{\"user\":{\"cookie\":\"BDUSS=invalid\"}}");
        assertRejectedOrUnknown(CloudCookieChecker.probe(CloudCookieChecker.BD));
    }

    @Test
    void yunInvalidToken() throws Exception {
        String token = Base64.getEncoder().encodeToString("x:13900000000".getBytes(StandardCharsets.UTF_8));
        write(".yun139", "{\"user\":{\"cookie\":\"" + token + "\"}}");
        assertRejectedOrUnknown(CloudCookieChecker.probe(CloudCookieChecker.YUN));
    }

    @Test
    void tianyiInvalidAccount() throws Exception {
        String username = System.getProperty("test.tianyi.username");
        String password = System.getProperty("test.tianyi.password");
        assumeTrue(username != null && password != null, "未提供 -Dtest.tianyi.username/password，跳过天翼联网登录检测");
        write(".tianyi", "{\"user\":{\"cookie\":\"{\\\"username\\\":\\\"" + username + "\\\",\\\"password\\\":\\\"" + password + "\\\"}\"}}");
        assertRejectedOrUnknown(CloudCookieChecker.probe(CloudCookieChecker.TIANYI));
    }

    // ------------------------------------------------------- 真实凭证（可选）

    @Test
    void realQuarkCookieIsValid() throws Exception {
        String cookie = System.getProperty("test.cookie.quark");
        assumeTrue(cookie != null && !cookie.isEmpty(), "未提供 -Dtest.cookie.quark，跳过");
        write(".quark", "{\"user\":{\"cookie\":\"" + escape(cookie) + "\"}}");
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.QUARK));
    }

    @Test
    void realUcCookieIsValid() throws Exception {
        String cookie = System.getProperty("test.cookie.uc");
        assumeTrue(cookie != null && !cookie.isEmpty(), "未提供 -Dtest.cookie.uc，跳过");
        write(".uc", "{\"user\":{\"cookie\":\"" + escape(cookie) + "\"}}");
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.UC));
    }

    @Test
    void realPan123TokenIsValid() throws Exception {
        String token = System.getProperty("test.cookie.pan123");
        assumeTrue(token != null && !token.isEmpty(), "未提供 -Dtest.cookie.pan123，跳过");
        write(".pan123", "{\"user\":{\"cookie\":\"" + escape(token) + "\"}}");
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.PAN123));
    }

    @Test
    void realBaiduCookieIsValid() throws Exception {
        String cookie = System.getProperty("test.cookie.bd");
        assumeTrue(cookie != null && !cookie.isEmpty(), "未提供 -Dtest.cookie.bd，跳过");
        write(".bd", "{\"user\":{\"cookie\":\"" + escape(cookie) + "\"}}");
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.BD));
    }

    @Test
    void allProbeReportsEveryDrive() throws Exception {
        write(".quark", "{\"user\":{\"cookie\":\"invalid_cookie=1\"}}");
        write(".pan123", "{\"user\":{\"cookie\":\"invalid-token\"}}");
        String report = CloudCookieChecker.probeAll();
        for (String name : new String[]{"夸克", "UC", "天翼", "移动", "百度", "123"}) {
            assertTrue(report.contains(name), "汇总应包含 " + name + "：" + report);
        }
        assertTrue(report.lines().count() == 6, "应有 6 行：" + report);
    }

    private void assertValid(String text) {
        assertNotNull(text);
        assertTrue(text.contains("有效") && !text.contains("已失效"), "真实凭证应为有效：" + text);
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private static String text(Status status) {
        return CloudCookieChecker.text(status);
    }
}
