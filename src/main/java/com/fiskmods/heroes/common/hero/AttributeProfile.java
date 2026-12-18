package com.fiskmods.heroes.common.hero;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AttributeProfile {
    private final String name;
    private boolean inheritDefaults = false;
    private boolean revokeAugments = false;
    private final List<AttributeEntry> attributes = new ArrayList<>();

    public AttributeProfile(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public void inheritDefaults() {
        this.inheritDefaults = true;
    }

    public void revokeAugments() {
        this.revokeAugments = true;
    }

    public void addAttribute(String attributeName, double amount, int operation) {
        attributes.add(new AttributeEntry(HeroAttribute.fromName(attributeName), amount, operation));
    }

    public boolean isInheritDefaults() {
        return inheritDefaults;
    }

    public boolean isRevokeAugments() {
        return revokeAugments;
    }

    public List<AttributeEntry> getAttributes() {
        return Collections.unmodifiableList(attributes);
    }
}
