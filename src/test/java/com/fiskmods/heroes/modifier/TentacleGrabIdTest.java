package com.fiskmods.heroes.modifier;

import com.fiskmods.heroes.common.data.HeroDataImpl;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TentacleGrabIdTest {
    private static int grabId(HeroDataImpl data) throws Exception {
        Method m = Class.forName("com.fiskmods.heroes.common.hero.modifier.combat.TentaclesModifier").getDeclaredMethod("grabId",
                com.fiskmods.heroes.common.data.IHeroData.class);
        m.setAccessible(true);
        return (int) m.invoke(null, data);
    }

    @Test
    void unsetGrabIdIsNotEntityZero() throws Exception {
        HeroDataImpl data = new HeroDataImpl();
        assertEquals(-1, grabId(data));
        data.set("fiskheroes:tentacle_grab_id", 42, false);
        assertEquals(42, grabId(data));
        data.set("fiskheroes:tentacle_grab_id", -1, false);
        assertEquals(-1, grabId(data));
    }
}
