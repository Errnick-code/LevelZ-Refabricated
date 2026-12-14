package dev.errnicraft.levelz_refabricated.init;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class RestrictionInit {

    public static final Logger LOGGER = LogManager.getLogger("LevelZ");

    public static void init() {

        LOGGER.info("RestrictionInit: no-op (loaders registered in LoaderInit).");
    }
}
