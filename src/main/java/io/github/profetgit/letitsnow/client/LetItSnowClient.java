package io.github.profetgit.letitsnow.client;

import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client entry. */
public final class LetItSnowClient implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("Let it snow!");

    @Override
    public void onInitializeClient() {
        LOG.info("Let it snow! client loaded");
    }
}
