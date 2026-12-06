package com.neighborsbear.solarapocalypseplus.core;

import java.util.Optional;

/** 재앙 단계. 순서가 곧 진행 순서다. */
public enum Stage {
    GRACE("grace"),
    STAGE_1("stage_1"),
    STAGE_2("stage_2"),
    STAGE_3("stage_3"),
    STAGE_4("stage_4"),
    LAST("last"),
    DOOM("doom");

    private final String id;

    Stage(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static Optional<Stage> byId(String id) {
        for (Stage stage : values()) {
            if (stage.id.equals(id)) {
                return Optional.of(stage);
            }
        }
        return Optional.empty();
    }
}