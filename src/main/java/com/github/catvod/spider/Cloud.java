package com.github.catvod.spider;


import com.github.catvod.api.Pan123Api;
import com.github.catvod.crawler.Spider;
import com.github.catvod.crawler.SpiderDebug;
import com.github.catvod.utils.Json;
import com.github.catvod.utils.Path;
import com.github.catvod.utils.Util;
import com.google.gson.JsonObject;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.tuple.ImmutablePair;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static com.github.catvod.api.TianyiApi.URL_CONTAIN;
import static com.github.catvod.spider.Quark.patternQuark;
import static com.github.catvod.spider.UC.patternUC;

/**
 * @author ColaMint & Adam & FongMi
 */
public class Cloud extends Spider {
    private Quark quark = null;
    private Ali ali = null;
    private UC uc = null;
    private TianYi tianYi = null;
    private YiDongYun yiDongYun = null;
    private BaiDuPan baiDuPan = null;
    private Pan123 pan123 = null;
    private static final Map<String, ImmutablePair<List<String>, List<String>>> resultMap = new HashMap<>();

    private boolean isQuarkInit = false;
    private boolean isAliInit = false;
    private boolean isUCInit = false;
    private boolean isUCTokenInit = false;
    private boolean isTianYiInit = false;
    private boolean isYiDongYunInit = false;
    private boolean isBaiDuPanInit = false;
    private boolean isPan123Init = false;

    //获取配置文件状态
    private void getConfigFileState() {


        File[] files = Path.tv().listFiles(file -> file.getName().startsWith("."));
        if (files != null) {
            for (File file : files) {
                if (file.getName().equals(".quark")) {
                    isQuarkInit = true;
                }
                if (file.getName().equals(".ali")) {
                    isAliInit = true;
                }
                if (file.getName().equals(".uc")) {
                    isUCInit = true;
                }
                if (file.getName().equals(".uctoken")) {
                    isUCTokenInit = true;
                }
                if (file.getName().equals(".tianyi")) {
                    isTianYiInit = true;
                }
                if (file.getName().equals(".yun139")) {
                    isYiDongYunInit = true;
                }
                if (file.getName().equals(".bd")) {
                    isBaiDuPanInit = true;
                }
                if (file.getName().equals(".pan123")) {
                    isPan123Init = true;
                }
            }
        }
    }

    /**
     * 初始化各网盘。
     * <p>
     * 任何一个网盘初始化失败（cookie 失效、网络异常、配置文件异常等）只跳过该网盘，
     * 不会向外抛出异常，因此不会影响集成类（继承 Cloud 的聚合/搜索爬虫）自身的初始化。
     * 同时保证初始化失败的网盘引用一定为 null，避免留下“半初始化”实例导致后续调用出错。
     * <p>
     * 为兼容子类的 {@code init(String extend) throws Exception} 覆写，这里保留 throws 声明，但内部不再抛出。
     */
    @Override
    public void init(String extend) throws Exception {
        try {
            getConfigFileState();
        } catch (Throwable e) {
            SpiderDebug.log("读取网盘配置文件状态失败，按未配置处理：" + e);
        }

        JsonObject ext = parseExtend(extend);

        if (isQuarkInit) {
            try {
                Quark drive = new Quark();
                drive.init(getString(ext, "cookie"));
                quark = drive;
            } catch (Throwable e) {
                quark = null;
                SpiderDebug.log("夸克网盘初始化失败，已跳过：" + e);
            }
        }
        /* if (isAliInit) {
            ali = new Ali();
            ali.init(ext.has("token") ? ext.get("token").getAsString() : "");
        }*/
        if (isUCInit && isUCTokenInit) {
            try {
                UC drive = new UC();
                drive.init(getString(ext, "uccookie"));
                uc = drive;
            } catch (Throwable e) {
                uc = null;
                SpiderDebug.log("UC 网盘初始化失败，已跳过：" + e);
            }
        }
        if (isTianYiInit) {
            try {
                TianYi drive = new TianYi();
                drive.init(getString(ext, "tianyicookie"));
                tianYi = drive;
            } catch (Throwable e) {
                tianYi = null;
                SpiderDebug.log("天翼网盘初始化失败，已跳过：" + e);
            }
        }
        if (isYiDongYunInit) {
            try {
                YiDongYun drive = new YiDongYun();
                drive.init("");
                yiDongYun = drive;
            } catch (Throwable e) {
                yiDongYun = null;
                SpiderDebug.log("移动云盘初始化失败，已跳过：" + e);
            }
        }
        if (isBaiDuPanInit) {
            try {
                BaiDuPan drive = new BaiDuPan();
                drive.init("");
                baiDuPan = drive;
            } catch (Throwable e) {
                baiDuPan = null;
                SpiderDebug.log("百度网盘初始化失败，已跳过：" + e);
            }
        }
        if (isPan123Init) {
            try {
                Pan123 drive = new Pan123();
                drive.init("");
                pan123 = drive;
            } catch (Throwable e) {
                pan123 = null;
                SpiderDebug.log("123 网盘初始化失败，已跳过：" + e);
            }
        }
    }

    /**
     * 解析扩展配置，异常或非对象格式时按空配置处理，避免影响集成类初始化
     */
    private static JsonObject parseExtend(String extend) {
        if (StringUtils.isAllBlank(extend)) return new JsonObject();
        try {
            JsonObject object = Json.safeObject(extend);
            return object == null ? new JsonObject() : object;
        } catch (Throwable e) {
            SpiderDebug.log("扩展配置解析失败，按空配置处理：" + e);
            return new JsonObject();
        }
    }

    /**
     * 安全读取扩展配置中的字符串字段，缺失或类型异常时返回空串
     */
    private static String getString(JsonObject ext, String key) {
        if (ext == null || key == null || !ext.has(key)) return "";
        try {
            return ext.get(key).isJsonNull() ? "" : ext.get(key).getAsString();
        } catch (Throwable e) {
            return "";
        }
    }

    @Override
    public String detailContent(List<String> shareUrl) throws Exception {
       /* if (shareUrl.get(0).matches(Ali.pattern.pattern())) {
            return ali.detailContent(shareUrl);
        } else*/
        if (shareUrl.get(0).matches(patternQuark) && quark != null) {
            return quark.detailContent(shareUrl);
        } else if (shareUrl.get(0).matches(patternUC) && uc != null) {
            return uc.detailContent(shareUrl);
        } else if (shareUrl.get(0).contains(URL_CONTAIN) && tianYi != null) {
            return tianYi.detailContent(shareUrl);
        } else if (shareUrl.get(0).contains(YiDongYun.URL_START) && yiDongYun != null) {
            return yiDongYun.detailContent(shareUrl);
        } else if (shareUrl.get(0).contains(BaiDuPan.URL_START) && baiDuPan != null) {
            return baiDuPan.detailContent(shareUrl);
        } else if (shareUrl.get(0).matches(Pan123Api.regex) && pan123 != null) {
            SpiderDebug.log("Pan123Api shareUrl：" + Json.toJson(shareUrl));
            return pan123.detailContent(shareUrl);
        }
        return null;
    }

    @Override
    public String playerContent(String flag, String id, List<String> vipFlags) throws Exception {
        if (flag.contains("quark") && quark != null) {
            return quark.playerContent(flag, id, vipFlags);
        } else if (flag.contains("uc") && uc != null) {
            return uc.playerContent(flag, id, vipFlags);
        } else if (flag.contains("天意") && tianYi != null) {
            return tianYi.playerContent(flag, id, vipFlags);
        } else if (flag.contains("移动") && yiDongYun != null) {
            return yiDongYun.playerContent(flag, id, vipFlags);
        }/* else {
            return ali.playerContent(flag, id, vipFlags);
        }*/ else if (flag.contains("BD") && baiDuPan != null) {
            return baiDuPan.playerContent(flag, id, vipFlags);
        } else if (flag.contains("pan123") && pan123 != null) {
            return pan123.playerContent(flag, id, vipFlags);
        }/*else {
            return ali.playerContent(flag, id, vipFlags);
        }*/
        return null;
    }

    protected String detailContentVodPlayFrom(List<String> shareLinks) {
        ImmutablePair<List<String>, List<String>> pairs = resultMap.get(Util.MD5(Json.toJson(shareLinks)));
        if (pairs != null && pairs.left != null && !pairs.left.isEmpty()) {
            return StringUtils.join(pairs.right, "$$$");
        }

        getPlayFromAndUrl(shareLinks);
        pairs = resultMap.get(Util.MD5(Json.toJson(shareLinks)));
        if (pairs != null && pairs.left != null && !pairs.left.isEmpty()) {
            return StringUtils.join(pairs.right, "$$$");
        }
        return "";
    }

    protected String detailContentVodPlayUrl(List<String> shareLinks) throws ExecutionException, InterruptedException {

        ImmutablePair<List<String>, List<String>> pairs = resultMap.get(Util.MD5(Json.toJson(shareLinks)));
        if (pairs != null && pairs.left != null && !pairs.left.isEmpty()) {
            return StringUtils.join(pairs.left, "$$$");
        }

        getPlayFromAndUrl(shareLinks);
        pairs = resultMap.get(Util.MD5(Json.toJson(shareLinks)));
        if (pairs != null && pairs.left != null && !pairs.left.isEmpty()) {
            return StringUtils.join(pairs.left, "$$$");
        }
        return "";
    }


    //同時获取from 和url ，放入缓存，只要一个函数执行就行，避免重复执行
    private void getPlayFromAndUrl(List<String> shareLinks) {
        ExecutorService service = Executors.newFixedThreadPool(4);
        try {  //首先清空缓存，避免太多缓存
            resultMap.clear();
            List<String> urls = new ArrayList<>();
            List<String> froms = new ArrayList<>();
            Map<String, String> map = new ConcurrentHashMap<>(shareLinks.size());


            CountDownLatch latch = new CountDownLatch(shareLinks.size());
            int i = 0;
            for (String shareLink : shareLinks) {

                int finalI = ++i;
                service.submit(() -> {

                    String url = "";
                    String from = "";
                    if (shareLink.matches(Util.patternUC) && uc != null) {
                        url = uc.detailContentVodPlayUrl(List.of(shareLink));
                        from = uc.detailContentVodPlayFrom(List.of(shareLink), finalI);
                    } else if (shareLink.matches(Util.patternQuark) && quark != null) {
                        url = quark.detailContentVodPlayUrl(List.of(shareLink));
                        from = quark.detailContentVodPlayFrom(List.of(shareLink), finalI);
                    }/* else if (shareLink.matches(Util.patternAli)) {
                urls.add(ali.detailContentVodPlayUrl(List.of(shareLink)));
            } */ else if (shareLink.contains(URL_CONTAIN) && tianYi != null) {
                        url = tianYi.detailContentVodPlayUrl(List.of(shareLink));
                        from = tianYi.detailContentVodPlayFrom(List.of(shareLink), finalI);
                    } else if (shareLink.contains(YiDongYun.URL_START) && yiDongYun != null) {
                        url = yiDongYun.detailContentVodPlayUrl(List.of(shareLink));
                        from = yiDongYun.detailContentVodPlayFrom(List.of(shareLink), finalI);
                    } else if (shareLink.contains(BaiDuPan.URL_START) && baiDuPan != null) {
                        url = baiDuPan.detailContentVodPlayUrl(List.of(shareLink));
                        from = baiDuPan.detailContentVodPlayFrom(List.of(shareLink), finalI);
                    } else if (shareLink.matches(Pan123Api.regex) && pan123 != null) {
                        url = pan123.detailContentVodPlayUrl(List.of(shareLink));
                        from = pan123.detailContentVodPlayFrom(List.of(shareLink), finalI);
                    }
                    //只有连接不为空才放入进去
                    if (StringUtils.isNoneBlank(url)) {

                        map.put(url, from);
                    }
                    latch.countDown();

                });


            }

            latch.await();
            map.forEach((k, v) -> {
                urls.add(k);
                froms.add(v);
            });

            resultMap.put(Util.MD5(Json.toJson(shareLinks)), new ImmutablePair<>(urls, froms));

            SpiderDebug.log("---urls：" + Json.toJson(urls));
            SpiderDebug.log("---froms：" + Json.toJson(froms));
        } catch (Exception e) {
            SpiderDebug.log("获取异步结果出错：" + e);
        } finally {
            service.shutdown();
        }


    }
}
