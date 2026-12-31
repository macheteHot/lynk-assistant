package com.geely.lynkassistant;

/** 小卡（2×1）槽位 5。 */
public class CardWidgetSmall5 extends BaseCardWidget {
    @Override
    int slot() {
        return 5;
    }

    @Override
    int fixedLayout() {
        return R.layout.card_fixed_small;
    }
}
