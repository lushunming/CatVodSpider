package com.github.catvod.api;


import com.github.catvod.bean.yun.Cache;
import com.github.catvod.bean.yun.User;
import com.github.catvod.spider.Init;
import com.github.catvod.utils.Notify;
import com.github.catvod.utils.Path;
import com.github.catvod.utils.Swings;
import com.github.catvod.utils.Util;
import org.apache.commons.lang3.StringUtils;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextField;
import java.io.File;

public class YunTokenHandler {

    private final Cache cache;

    public File getCache() {
        return Path.tv("yun139");
    }

    private YunTokenHandler() {
        cache = Cache.objectFrom(Path.read(getCache()));
    }

    private static class Loader {
        static volatile YunTokenHandler INSTANCE = new YunTokenHandler();
    }

    public static YunTokenHandler get() {
        return Loader.INSTANCE;
    }


    public String getToken() {
        User user = cache.getUser();
         return user.getCookie();
        //return "cGM6MTg4OTY3ODE2MDE6eTM1Tjd1dG58MXxSQ1N8MTc1NDQ2OTgwNzEyOXxzMlN0T1VEV3lOVmF5V3pNbGFfM2tJbVp1ZmlqSHBqaEhTSzVyNHZqVXNRLmlhV3loSUxHNDFkMUI5N1BqXzhWN0dtVWtKLnBTclhpNGpZU1EuTGZWMTV3MVFoZmNpcEVoZkxUV2tvYjB0bkFTYV9RTUhhaHhveWx6YkdmcEhQdjNCS1lrbnp1LkxaWDdKOE40YkNNRjkzT3piNmx2Y0d3TWdVUkl5b18ubVUt";
    }
    /**
     * 点击“设置Cookie”时弹出输入框，粘贴移动云盘 Token（Authorization: Basic 后面那段）。
     * 之前这里没有实现，Introduce 里对应的分支被注释掉，点击后直接返回、什么都不发生。
     */
    public void startFlow() {
        Init.run(this::showInput);
    }

    private void showInput() {
        try {
            JPanel jPanel = new JPanel();
            jPanel.setSize(Swings.dp2px(200), Swings.dp2px(80));

            JTextField textField = new JTextField();
            textField.setName("token");
            textField.setColumns(Swings.dp2px(38));
            JButton button = new JButton("Ok");
            jPanel.add(textField);
            jPanel.add(button);

            JDialog jDialog = Util.showDialog(jPanel, "请输入移动云盘Token");
            button.addActionListener((event) -> {
                onPositive(textField.getText());
                jDialog.dispose();
            });
        } catch (Exception ignored) {
        }
    }

    private void onPositive(String token) {
        if (StringUtils.isBlank(token)) return;
        User user = cache.getUser();
        user.setCookie(token.trim());
        cache.setUser(user); // 内部会 save()
        Notify.show("移动云盘Token已保存");
    }
}
