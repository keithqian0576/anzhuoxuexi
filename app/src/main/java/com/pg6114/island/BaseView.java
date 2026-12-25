package com.pg6114.island;

import android.view.View;

abstract class BaseView {
    final MainActivity m;
    final Vocab v;
    final Store s;
    final Speech sp;

    BaseView(MainActivity m) {
        this.m = m;
        this.v = m.vocab;
        this.s = m.store;
        this.sp = m.speech;
    }

    abstract View render();

    final void refresh() { m.refresh(); }
    final void toast(String msg) { m.toast(msg); }
}
