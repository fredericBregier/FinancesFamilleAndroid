package org.famille.finances.backend;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

import org.famille.finances.configuration.AndroidFinancesConfigStore;
import org.famille.finances.configuration.ConfigurationFinancesService;
import org.famille.finances.metier.TransactionRunner;
import org.famille.finances.metier.proxy.MetierInterface;
import org.famille.finances.metier.usecase.CalculDeltaAjustement;
import org.famille.finances.metier.usecase.CalculParMois;
import org.famille.finances.metier.usecase.Interet;
import org.famille.finances.metier.usecase.ServiceProjection;
import org.famille.finances.metier.usecase.StatistiquesDepensesNatureService;
import org.famille.finances.metier.usecase.VirementService;

import java.util.Objects;

public final class FinancesContainer {
    private static volatile FinancesContainer instance;

    private final AndroidFinancesConfigStore configStore;
    private final ConfigurationFinancesService configurationService;
    private final MetierInterface metierInterface;
    private final TransactionRunner transactionRunner;
    private final Interet interet;
    private final CalculParMois calculParMois;
    private final StatistiquesDepensesNatureService statistiquesDepensesNatureService;
    private final CalculDeltaAjustement calculDeltaAjustement;
    private final ServiceProjection serviceProjection;
    private final VirementService virementService;

    private FinancesContainer(final Context context, final SQLiteDatabase db) {
        final Context appContext = Objects.requireNonNull(context, "Context ne peut pas être null")
                .getApplicationContext();
        Objects.requireNonNull(db, "SQLiteDatabase ne peut pas être null");

        final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

        this.configStore = new AndroidFinancesConfigStore(appContext, mapper);
        this.configurationService = new ConfigurationFinancesService(appContext, configStore);

        this.metierInterface = new MetierInterface(db);
        this.transactionRunner = new SqliteTransactionRunner(db);
        this.interet = new Interet();
        this.calculParMois = new CalculParMois(interet, metierInterface);
        this.statistiquesDepensesNatureService =
                new StatistiquesDepensesNatureService(calculParMois, metierInterface);
        this.calculDeltaAjustement =
                new CalculDeltaAjustement(interet, statistiquesDepensesNatureService,
                        metierInterface);
        this.serviceProjection =
                new ServiceProjection(calculParMois, metierInterface, calculDeltaAjustement);
        this.virementService =
                new VirementService(calculDeltaAjustement, metierInterface, transactionRunner);
    }

    public static synchronized void init(final Context context, final SQLiteDatabase db) {
        instance = new FinancesContainer(context, db);
    }

    public static FinancesContainer getInstance() {
        final FinancesContainer current = instance;
        if (current == null) {
            throw new IllegalStateException("FinancesContainer non initialisé");
        }
        return current;
    }

    public static synchronized ConfigurationFinancesService initConfig(final Context context) {
        final Context appContext = Objects.requireNonNull(context, "Context ne peut pas être null")
                .getApplicationContext();
        final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        final AndroidFinancesConfigStore store = new AndroidFinancesConfigStore(appContext, mapper);
        return new ConfigurationFinancesService(appContext, store);
    }

    public AndroidFinancesConfigStore configStore() {
        return configStore;
    }

    public ConfigurationFinancesService configurationService() {
        return configurationService;
    }

    public MetierInterface metierInterface() {
        return metierInterface;
    }

    public TransactionRunner transactionRunner() {
        return transactionRunner;
    }

    public CalculDeltaAjustement calculDeltaAjustement() {
        return calculDeltaAjustement;
    }

    public CalculParMois calculParMois() {
        return calculParMois;
    }

    public Interet interet() {
        return interet;
    }

    public ServiceProjection serviceProjection() {
        return serviceProjection;
    }

    public StatistiquesDepensesNatureService statistiquesDepensesNatureService() {
        return statistiquesDepensesNatureService;
    }

    public VirementService virementService() {
        return virementService;
    }
}