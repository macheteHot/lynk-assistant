package com.geely.lynkassistant;

/** 小卡（2×1）槽位 1。 */
public class CardWidgetSmall1 extends BaseCardWidget {
    @Override
    int slot() {
        return 1;
    }

    @Override
    int fixedLayout() {
        return R.layout.card_fixed_small;
    }
}
