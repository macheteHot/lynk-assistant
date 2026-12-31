package com.geely.lynkassistant;

/** 小卡（2×1）槽位 4。 */
public class CardWidgetSmall4 extends BaseCardWidget {
    @Override
    int slot() {
        return 4;
    }

    @Override
    int fixedLayout() {
        return R.layout.card_fixed_small;
    }
}
