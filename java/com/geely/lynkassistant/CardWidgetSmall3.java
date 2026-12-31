package com.geely.lynkassistant;

/** 小卡（2×1）槽位 3。 */
public class CardWidgetSmall3 extends BaseCardWidget {
    @Override
    int slot() {
        return 3;
    }

    @Override
    int fixedLayout() {
        return R.layout.card_fixed_small;
    }
}
