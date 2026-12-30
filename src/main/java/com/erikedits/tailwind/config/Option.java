package com.erikedits.tailwind.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks a setting field in one of the config sections. The settings screen is built from these:
 * every public field with this annotation gets a control (boolean = on/off button, int/double = slider,
 * enum = cycle button), in field order.
 *
 * Name and tooltip come from the language files:
 *   tailwind.option.&lt;section&gt;.&lt;field&gt;          the label
 *   tailwind.option.&lt;section&gt;.&lt;field&gt;.tooltip  the explanation (what it does, what it costs)
 * Enum values: tailwind.option.&lt;section&gt;.&lt;field&gt;.&lt;value in lower case&gt;
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.FIELD)
public @interface Option {
    /** Lowest value of a numeric setting. */
    double min() default 0;

    /** Highest value of a numeric setting. */
    double max() default 0;

    /** Slider step of a numeric setting. */
    double step() default 1;

    /**
     * Unit shown after a numeric value: "blocks", "percent", "ms", "count" or "" (none).
     * The screen looks up tailwind.unit.&lt;unit&gt; for the label.
     */
    String unit() default "";

    /**
     * A value that means "no limit" / "off" for a numeric setting (shown as the text of
     * tailwind.option.&lt;section&gt;.&lt;field&gt;.special), or NaN for none.
     */
    double special() default Double.NaN;

    /** Small heading the screen puts above this setting and the following ones (lang key tailwind.group.&lt;group&gt;). */
    String group() default "";

    /** True when the change only takes effect after re-joining the world (F3+A is not enough). */
    boolean rejoin() default false;
}
