package dev.clowiance.buyer.economy;

import dev.clowiance.buyer.economy.impl.InternalEconomy;
import dev.clowiance.buyer.economy.impl.VaultEconomy;
import dev.clowiance.buyer.profile.ProfileManager;

import lombok.experimental.UtilityClass;

import java.util.logging.Logger;

@UtilityClass
public class EconomyFactory {

    public Economy create(String provider, ProfileManager profiles, Logger log) {
        if (!provider.equals("internal")) {
            var vault = VaultEconomy.tryCreate();
            if (vault.isPresent()) {
                return vault.get();
            }
            if (provider.equals("vault")) {
                log.warning("Провайдер vault запрошен, но экономика недоступна, используется внутренняя");
            }
        }
        return new InternalEconomy(profiles);
    }
}
