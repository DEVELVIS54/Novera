package com.fasodev.novera.server.parents;

/**
 * Calcul des frais de scolarité d'un élève pour l'espace parents. Reprend la règle du logiciel
 * de bureau ({@code PaiementService.calculerSolde}, {@code SubventionEtatService},
 * {@code SoldeEtudiant}) : un élève affecté par l'État, dont la subvention est encore active,
 * bénéficie d'une réduction selon son palier (CEP ou BEPC) ;
 * frais dus = frais normaux × (1 − réduction / 100) ; solde = frais dus − total payé.
 */
public final class ScolariteCalcul {

    /** Statuts repris de {@code SoldeEtudiant.getStatutTexte()} du bureau. */
    public static final String PAYE = "payé";
    public static final String PARTIEL = "partiellement";
    public static final String IMPAYE = "impayé";

    /**
     * Situation financière d'un élève pour une année scolaire.
     *
     * @param fraisNormaux         somme des frais de la classe
     * @param reductionPourcentage réduction de subvention appliquée (0 à 100)
     * @param reductionMontant     montant retiré par la subvention
     * @param fraisDus             frais après réduction
     * @param totalPaye            somme des paiements
     * @param resteAPayer          ce qui reste dû (jamais négatif)
     * @param tropPercu            ce qui a été payé en plus des frais dus (jamais négatif)
     * @param statut               {@link #PAYE}, {@link #PARTIEL} ou {@link #IMPAYE}
     */
    public record Solde(double fraisNormaux, double reductionPourcentage, double reductionMontant,
                        double fraisDus, double totalPaye, double resteAPayer, double tropPercu,
                        String statut) {}

    private ScolariteCalcul() {
    }

    /** Calcule la situation complète à partir des frais de la classe, de la réduction et des paiements. */
    public static Solde calculer(double fraisNormaux, double pourcentageReduction, double totalPaye) {
        double frais = arrondir(Math.max(0, fraisNormaux));
        double paye = arrondir(Math.max(0, totalPaye));
        double dus = fraisDus(frais, pourcentageReduction);
        double solde = arrondir(dus - paye);
        String statut = solde <= 0 ? PAYE : (paye > 0 ? PARTIEL : IMPAYE);
        return new Solde(frais, pourcentageReduction, arrondir(frais - dus), dus, paye,
            Math.max(0, solde), Math.max(0, -solde), statut);
    }

    /** Pourcentage de réduction applicable (0 si l'élève n'est pas concerné). */
    public static double pourcentageReduction(boolean affecteEtat, boolean subventionActive, String palier,
                                              double reductionCep, double reductionBepc) {
        if (!affecteEtat || !subventionActive) {
            return 0;
        }
        double pourcentage = switch (palier == null ? "" : palier) {
            case "CEP" -> reductionCep;
            case "BEPC" -> reductionBepc;
            default -> 0;
        };
        // Le bureau refuse déjà les valeurs hors 0–100 à la saisie ; on borne par sécurité.
        return Math.max(0, Math.min(100, pourcentage));
    }

    /** Frais dus après réduction, arrondis au centime. */
    public static double fraisDus(double fraisNormaux, double pourcentageReduction) {
        return arrondir(fraisNormaux * (1 - pourcentageReduction / 100.0));
    }

    /** Reste à payer (jamais négatif : un trop-perçu n'est pas affiché comme une dette). */
    public static double resteAPayer(double fraisDus, double totalPaye) {
        return arrondir(Math.max(0, fraisDus - totalPaye));
    }

    private static double arrondir(double valeur) {
        return Math.round(valeur * 100.0) / 100.0;
    }
}
