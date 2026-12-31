package com.geely.lynkassistant;

/** 小卡（2×1）槽位 6。 */
public class CardWidgetSmall6 extends BaseCardWidget {
    @Override
    int slot() {
        return 6;
    }

    @Override
    int fixedLayout() {
        return R.layout.card_fixed_small;
    }
}
