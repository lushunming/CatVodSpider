import com.github.catvod.utils.CloudCookieChecker;
import com.github.catvod.utils.CloudCookieChecker.Status;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CloudCookieChecker 单元测试。
 *
 * <p>全部用例只读本地缓存文件，不发起任何网络请求：
 * 未配置的网盘在 probe() 中会提前返回，已配置的网盘不调用 probe()。
 * 缓存目录通过 -Dcatvod.tv.dir 重定向到 JUnit 临时目录。
 */
class CloudCookieCheckerTest {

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

    private void write(String name, String json) throws Exception {
        Files.write(new File(tvDir.toFile(), name).toPath(), json.getBytes(StandardCharsets.UTF_8));
    }

    private static String quark(String cookie) {
        return "{\"user\":{\"cookie\":\"" + cookie + "\"}}";
    }

    // ---------------------------------------------------------------- 未配置

    @Test
    void emptyDir_allNotConfigured() {
        List<Status> all = CloudCookieChecker.all();
        assertEquals(6, all.size(), "应包含 6 个网盘");
        for (Status status : all) {
            assertFalse(status.configured, status.name + " 不应被识别为已配置");
            assertTrue(CloudCookieChecker.text(status).contains("未配置"), CloudCookieChecker.text(status));
        }
    }

    @Test
    void emptyDir_summaryShowsAllMissing() {
        assertEquals("夸克✗  UC✗  天翼✗  移动✗  百度✗  123✗", CloudCookieChecker.summary());
    }

    @Test
    void probeNotConfigured_returnsWithoutNetwork() {
        assertEquals("夸克：未配置", CloudCookieChecker.probe(CloudCookieChecker.QUARK));
        assertEquals("UC：未配置", CloudCookieChecker.probe(CloudCookieChecker.UC));
        assertEquals("天翼：未配置", CloudCookieChecker.probe(CloudCookieChecker.TIANYI));
        assertEquals("移动：未配置", CloudCookieChecker.probe(CloudCookieChecker.YUN));
        assertEquals("百度：未配置", CloudCookieChecker.probe(CloudCookieChecker.BD));
        assertEquals("123：未配置", CloudCookieChecker.probe(CloudCookieChecker.PAN123));
    }

    @Test
    void probeUnknownDrive() {
        assertEquals("未知网盘", CloudCookieChecker.probe("not-exist"));
        assertEquals("未知网盘", CloudCookieChecker.text(null));
        assertNull(CloudCookieChecker.check("not-exist"));
    }

    // ---------------------------------------------------------------- 夸克

    @Test
    void quarkConfigured() throws Exception {
        write(".quark", quark("__pus=abc;__puus=def"));
        Status status = CloudCookieChecker.check(CloudCookieChecker.QUARK);
        assertNotNull(status);
        assertTrue(status.configured);
        assertFalse(status.expired);
        assertTrue(status.updatedAt > 0, "应带缓存更新时间");
        String text = CloudCookieChecker.text(status);
        assertTrue(text.startsWith("夸克：已配置"), text);
        assertTrue(text.contains("更新于"), text);
    }

    @Test
    void quarkWithoutLoginFlagHasNote() throws Exception {
        write(".quark", quark("only_anonymous=1"));
        Status status = CloudCookieChecker.check(CloudCookieChecker.QUARK);
        assertTrue(status.configured);
        assertTrue(status.note.contains("__pus"), "缺少登录态时应给出提示：" + status.note);
    }

    @Test
    void quarkCacheWithoutCookieIsNotConfigured() throws Exception {
        write(".quark", "{\"user\":{}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.QUARK);
        assertFalse(status.configured);
        assertTrue(CloudCookieChecker.text(status).contains("缓存里没有 cookie"), CloudCookieChecker.text(status));
    }

    @Test
    void brokenJsonNeverThrows() throws Exception {
        write(".quark", "not-a-json");
        write(".pan123", "{{{");
        assertDoesNotThrow(() -> {
            for (Status status : CloudCookieChecker.all()) CloudCookieChecker.text(status);
        });
        assertFalse(CloudCookieChecker.check(CloudCookieChecker.QUARK).configured);
        assertFalse(CloudCookieChecker.check(CloudCookieChecker.PAN123).configured);
    }

    // ---------------------------------------------------------------- UC

    @Test
    void ucTokenLoginIsRecognized() throws Exception {
        write(".uctoken", "{\"user\":{\"cookie\":\"scan-token\"}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.UC);
        assertTrue(status.configured);
        assertTrue(status.note.contains("扫码 Token"), status.note);
        assertTrue(status.updatedAt > 0);
    }

    @Test
    void ucEmptyCookieIsNotConfigured() throws Exception {
        write(".uc", "{\"user\":{\"cookie\":\"\"}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.UC);
        assertFalse(status.configured);
        assertTrue(status.note.contains("缓存里没有 cookie"), status.note);
    }

    // ---------------------------------------------------------------- 天翼

    @Test
    void tianyiAccountIsMasked() throws Exception {
        write(".tianyi", "{\"user\":{\"cookie\":\"{\\\"username\\\":\\\"13800001111\\\",\\\"password\\\":\\\"pwd\\\"}\"}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.TIANYI);
        assertTrue(status.configured);
        assertEquals("138****11", status.account);
        assertTrue(CloudCookieChecker.text(status).contains("138****11"));
    }

    @Test
    void tianyiBlankPasswordIsNotConfigured() throws Exception {
        write(".tianyi", "{\"user\":{\"cookie\":\"{\\\"username\\\":\\\"13800001111\\\",\\\"password\\\":\\\"\\\"}\"}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.TIANYI);
        assertFalse(status.configured);
        assertTrue(status.note.contains("账号或密码为空"), status.note);
    }

    // ---------------------------------------------------------------- 移动

    @Test
    void yunTokenDecodedToMaskedPhone() throws Exception {
        String token = java.util.Base64.getEncoder().encodeToString("x:13900001111".getBytes(StandardCharsets.UTF_8));
        write(".yun139", quark(token));
        Status status = CloudCookieChecker.check(CloudCookieChecker.YUN);
        assertTrue(status.configured);
        assertEquals("139****11", status.account);
    }

    // ---------------------------------------------------------------- 百度

    @Test
    void baiduCookieWithoutBdussHasNote() throws Exception {
        write(".bd", quark("other=1"));
        Status status = CloudCookieChecker.check(CloudCookieChecker.BD);
        assertTrue(status.configured);
        assertTrue(status.note.contains("BDUSS"), status.note);
    }

    // ---------------------------------------------------------------- 123

    @Test
    void pan123Expired() throws Exception {
        write(".pan123", "{\"user\":{\"cookie\":\"tok\",\"userName\":\"alice@mail.com\",\"expire\":1000}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.PAN123);
        assertTrue(status.configured);
        assertTrue(status.expired);
        assertTrue(status.expireAt == 1000L);
        String text = CloudCookieChecker.text(status);
        assertTrue(text.contains("已过期"), text);
        assertTrue(text.contains("过期时间"), text);
    }

    @Test
    void pan123Valid() throws Exception {
        long future = System.currentTimeMillis() + 86400000L;
        write(".pan123", "{\"user\":{\"cookie\":\"tok\",\"userName\":\"alice@mail.com\",\"expire\":" + future + "}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.PAN123);
        assertTrue(status.configured);
        assertFalse(status.expired);
        assertTrue(CloudCookieChecker.text(status).contains("已配置"));
    }

    @Test
    void pan123BrokenStructureIsNotConfigured() throws Exception {
        write(".pan123", "{\"foo\":\"bar\"}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.PAN123);
        assertFalse(status.configured);
        assertTrue(status.note.contains("缓存结构异常"), status.note);
    }

    @Test
    void pan123WithoutExpireHasUnknownNote() throws Exception {
        write(".pan123", "{\"user\":{\"cookie\":\"tok\"}}");
        Status status = CloudCookieChecker.check(CloudCookieChecker.PAN123);
        assertTrue(status.configured);
        assertFalse(status.expired);
        assertEquals(0L, status.expireAt);
        assertTrue(status.note.contains("有效期未知"), status.note);
    }

    // ---------------------------------------------------------------- 汇总 / 映射

    @Test
    void summaryMarksConfiguredExpiredAndMissing() throws Exception {
        write(".quark", quark("__pus=abc"));
        write(".pan123", "{\"user\":{\"cookie\":\"tok\",\"expire\":1000}}");
        assertEquals("夸克✓  UC✗  天翼✗  移动✗  百度✗  123(已过期)", CloudCookieChecker.summary());
    }

    @Test
    void driveOfTidMapping() {
        assertEquals("uc", CloudCookieChecker.driveOf("1"));
        assertEquals("quark", CloudCookieChecker.driveOf("2"));
        assertEquals("tianyi", CloudCookieChecker.driveOf("3"));
        assertEquals("yun139", CloudCookieChecker.driveOf("4"));
        assertEquals("bd", CloudCookieChecker.driveOf("5"));
        assertEquals("pan123", CloudCookieChecker.driveOf("6"));
        assertNull(CloudCookieChecker.driveOf("7"));
        assertNull(CloudCookieChecker.driveOf(null));
    }

    @Test
    void allReturnsDrivesInDisplayOrder() {
        List<Status> all = CloudCookieChecker.all();
        assertEquals("夸克", all.get(0).name);
        assertEquals("UC", all.get(1).name);
        assertEquals("天翼", all.get(2).name);
        assertEquals("移动", all.get(3).name);
        assertEquals("百度", all.get(4).name);
        assertEquals("123", all.get(5).name);
    }
}
