import com.github.catvod.utils.CloudCookieChecker;
import com.github.catvod.utils.CloudCookieChecker.Status;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 直接测试本机真实缓存目录里的网盘凭证是否有效（不写任何文件、不复制到临时目录）。
 *
 * <p>默认目录：{@code C:\Users\Administrator\TV}，可用 {@code -Dcatvod.tv.dir=...} 覆盖。
 *
 * <p>运行方式（必须显式开联网开关）：
 * <pre>
 *   gradlew test --tests CloudCookieCheckerLocalTest -Dcloud.cookie.online=true
 *   gradlew test --tests CloudCookieCheckerLocalTest -Dcloud.cookie.online=true -Dcatvod.tv.dir=D:\other\TV
 * </pre>
 *
 * <p>也可以不走 JUnit，直接用 IDE 运行本类的 {@link #main(String[])}（会打印完整报告，不做断言）。
 *
 * <p>改完 cookie 后重跑即可；本类只读缓存，不会覆盖你的配置。
 */
//@EnabledIfSystemProperty(named = "cloud.cookie.online", matches = "true")
class CloudCookieCheckerLocalTest {

    /** 本机真实缓存目录 */
    private static final String DEFAULT_DIR = "C:\\Users\\Administrator\\TV";

    private String dir;

    @BeforeEach
    void setUp() {
        dir = System.getProperty("catvod.tv.dir", DEFAULT_DIR);
        assertTrue(new File(dir).isDirectory(), "缓存目录不存在：" + dir);
        System.setProperty("catvod.tv.dir", dir);
    }

    /**
     * 只打印不改判：先看每个网盘的本地状态与在线结论
     */
    @Test
    void report() {
        System.out.println("缓存目录：" + dir);
        System.out.println("== 本地状态 ==");
        for (Status status : CloudCookieChecker.all()) System.out.println("  " + CloudCookieChecker.text(status));
        System.out.println("== 在线检测 ==");
        System.out.println(CloudCookieChecker.probeAll());
    }

    @Test
    void quark() {
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.QUARK));
    }

    @Test
    void uc() {
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.UC));
    }

    @Test
    void tianyi() {
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.TIANYI));
    }

    @Test
    void pan123() {
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.PAN123));
    }

    @Test
    void baidu() {
        assertValid(CloudCookieChecker.probe(CloudCookieChecker.BD));
    }

    /**
     * 移动云盘：接口目前返回加密/异常体，无法给出确定结论，
     * 因此只要求“没有被判成已失效”，未配置则跳过校验。
     */
    @Test
    void yun() {
        String result = CloudCookieChecker.probe(CloudCookieChecker.YUN);
        System.out.println("[移动] " + result);
        if (result.contains("未配置")) return;
        assertFalse(result.contains("已失效"), "移动 cookie 已被判为失效：" + result);
    }

    /**
     * 有效 = 出现“有效”且没有“已失效”；未配置 / 无法确认 / 检测失败都会失败，并打印真实原因
     */
    private static void assertValid(String result) {
        System.out.println("[探测] " + result);
        assertFalse(result.contains("未配置"), "未配置：" + result);
        assertTrue(result.contains("有效") && !result.contains("已失效"), "无效：" + result);
    }

    // ---------------------------------------------------------------- 免 JUnit 入口

    /**
     * 直接 java 运行：只打印报告，不做断言（方便反复改 cookie 后看结论）
     */
    public static void main(String[] args) {
        String dir = System.getProperty("catvod.tv.dir", DEFAULT_DIR);
        System.setProperty("catvod.tv.dir", dir);
        System.out.println("缓存目录：" + dir);
        System.out.println("== 本地状态 ==");
        for (Status status : CloudCookieChecker.all()) System.out.println("  " + CloudCookieChecker.text(status));
        System.out.println("== 在线检测 ==");
        System.out.println(CloudCookieChecker.probeAll());
    }
}
