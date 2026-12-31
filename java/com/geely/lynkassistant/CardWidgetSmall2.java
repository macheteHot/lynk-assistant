package com.geely.lynkassistant;

/** 小卡（2×1）槽位 2。 */
public class CardWidgetSmall2 extends BaseCardWidget {
    @Override
    int slot() {
        return 2;
    }

    @Override
    int fixedLayout() {
        return R.layout.card_fixed_small;
    }
}
