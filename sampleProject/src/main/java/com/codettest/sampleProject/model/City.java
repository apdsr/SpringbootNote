package com.codettest.sampleProject.model;

import jakarta.persistence.Embeddable;

/**
 * Not an entity and not a table. Its fields become columns of the owning table.
 * Address embeds this, so address has city_name and pin_code.
 *
 * Follow-up questions:
 *
 * Q: Embeddable or a separate entity?
 * A: Embeddable when the value has no identity and belongs to one owner.
 *    An entity when it is shared, queried alone, or has its own lifecycle.
 *
 * Q: An entity embeds City twice, home and work. What breaks?
 * A: Both would map to city_name. @AttributeOverride renames the columns
 *    for one of them.
 */
@Embeddable
public class City {

    private String cityName;
    private String pinCode;

    public City() {
    }

    public City(String cityName, String pinCode) {
        this.cityName = cityName;
        this.pinCode = pinCode;
    }

    public String getCityName() {
        return cityName;
    }

    public void setCityName(String cityName) {
        this.cityName = cityName;
    }

    public String getPinCode() {
        return pinCode;
    }

    public void setPinCode(String pinCode) {
        this.pinCode = pinCode;
    }
}
