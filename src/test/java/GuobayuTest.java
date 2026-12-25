import com.github.catvod.spider.Guobayu;
import common.AssertUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;

public class GuobayuTest {

    private static Guobayu spider;

    @BeforeAll
    public static void init() throws Exception {
        spider = new Guobayu();
        spider.init("{\"site\":\"https://www.guobayu.com/\"}");
    }

    @Test
    public void homeTest() throws Exception {
        String s = spider.homeContent(true);
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s);
    }

    @Test
    public void cateTest() throws Exception {
        String s = spider.categoryContent("1", "1", false, new HashMap<>());
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s);
    }

    @Test
    public void detailTest() throws Exception {
        String s = spider.detailContent(List.of("https://www.guobayu.com/seo/6208.html"));
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s);
    }

    @Test
    public void searchTest() throws Exception {
        String s = spider.searchContent("斗破", false);
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s);
    }

    @Test
    public void playTest() throws Exception {
        String s = spider.playerContent("路线二", "/seoplay/6208-1-1.html", Collections.emptyList());
        System.out.println(s);
        AssertUtil.INSTANCE.assertResult(s);
    }
}
