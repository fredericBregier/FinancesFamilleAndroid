package org.famille.finances.ui.navigation

enum class FinanceTab(val route: String, val label: String) {
    COMPTES(FinancesRoutes.COMPTES, "Comptes"),
    NATURES("natures", "Natures"),
    COURBES("courbes", "Projection"),
    REPARTITION("repartition", "Répartition"),
    PRET("pret", "Prêt")
}