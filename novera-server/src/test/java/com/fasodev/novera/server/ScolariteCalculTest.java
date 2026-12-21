package com.fasodev.novera.server;

import com.fasodev.novera.server.parents.ScolariteCalcul;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScolariteCalculTest {

    @Test
    void un_eleve_non_affecte_n_a_pas_de_reduction() {
        assertEquals(0.0, ScolariteCalcul.pourcentageReduction(false, true, "CEP", 50, 30));
    }

    @Test
    void une_subvention_perdue_n_donne_plus_de_reduction() {
        assertEquals(0.0, ScolariteCalcul.pourcentageReduction(true, false, "BEPC", 50, 30));
    }

    @Test
    void la_reduction_depend_du_palier() {
        assertEquals(50.0, ScolariteCalcul.pourcentageReduction(true, true, "CEP", 50, 30));
        assertEquals(30.0, ScolariteCalcul.pourcentageReduction(true, true, "BEPC", 50, 30));
    }

    @Test
    void un_palier_absent_ou_inconnu_ne_donne_pas_de_reduction() {
        assertEquals(0.0, ScolariteCalcul.pourcentageReduction(true, true, null, 50, 30));
        assertEquals(0.0, ScolariteCalcul.pourcentageReduction(true, true, "", 50, 30));
        assertEquals(0.0, ScolariteCalcul.pourcentageReduction(true, true, "BAC", 50, 30));
    }

    @Test
    void le_pourcentage_reste_entre_0_et_100() {
        assertEquals(100.0, ScolariteCalcul.pourcentageReduction(true, true, "CEP", 250, 0));
        assertEquals(0.0, ScolariteCalcul.pourcentageReduction(true, true, "CEP", -10, 0));
    }

    @Test
    void les_frais_dus_appliquent_la_reduction() {
        assertEquals(50000.0, ScolariteCalcul.fraisDus(100000, 50));
        assertEquals(100000.0, ScolariteCalcul.fraisDus(100000, 0));
        assertEquals(0.0, ScolariteCalcul.fraisDus(100000, 100));
    }

    @Test
    void le_reste_a_payer_n_est_jamais_negatif() {
        assertEquals(30000.0, ScolariteCalcul.resteAPayer(50000, 20000));
        assertEquals(0.0, ScolariteCalcul.resteAPayer(50000, 50000));
        assertEquals(0.0, ScolariteCalcul.resteAPayer(50000, 70000));
    }

    // --- Solde complet (mêmes cas que PaiementService.calculerSolde du bureau) ---

    @Test
    void sans_subvention_le_reste_est_frais_moins_paye() {
        ScolariteCalcul.Solde s = ScolariteCalcul.calculer(75000, 0, 25000);
        assertEquals(75000.0, s.fraisNormaux());
        assertEquals(0.0, s.reductionMontant());
        assertEquals(75000.0, s.fraisDus());
        assertEquals(25000.0, s.totalPaye());
        assertEquals(50000.0, s.resteAPayer());
        assertEquals(0.0, s.tropPercu());
        assertEquals(ScolariteCalcul.PARTIEL, s.statut());
    }

    @Test
    void avec_subvention_la_reduction_est_retiree_avant_les_paiements() {
        double pourcentage = ScolariteCalcul.pourcentageReduction(true, true, "BEPC", 50, 30);
        ScolariteCalcul.Solde s = ScolariteCalcul.calculer(100000, pourcentage, 20000);
        assertEquals(30.0, s.reductionPourcentage());
        assertEquals(30000.0, s.reductionMontant());
        assertEquals(70000.0, s.fraisDus());
        assertEquals(50000.0, s.resteAPayer());
        assertEquals(ScolariteCalcul.PARTIEL, s.statut());
    }

    @Test
    void un_trop_paye_donne_un_reste_nul_et_un_trop_percu() {
        ScolariteCalcul.Solde s = ScolariteCalcul.calculer(100000, 50, 60000);
        assertEquals(50000.0, s.fraisDus());
        assertEquals(0.0, s.resteAPayer());
        assertEquals(10000.0, s.tropPercu());
        assertEquals(ScolariteCalcul.PAYE, s.statut());
    }

    @Test
    void sans_aucun_paiement_tout_reste_a_payer() {
        ScolariteCalcul.Solde s = ScolariteCalcul.calculer(60000, 0, 0);
        assertEquals(0.0, s.totalPaye());
        assertEquals(60000.0, s.resteAPayer());
        assertEquals(ScolariteCalcul.IMPAYE, s.statut());
    }

    @Test
    void paye_exactement_est_solde() {
        ScolariteCalcul.Solde s = ScolariteCalcul.calculer(60000, 0, 60000);
        assertEquals(0.0, s.resteAPayer());
        assertEquals(0.0, s.tropPercu());
        assertEquals(ScolariteCalcul.PAYE, s.statut());
    }

    @Test
    void les_centimes_ne_creent_pas_de_faux_reste() {
        // 33 333,33 × 3 ne doit pas laisser 0,01 FCFA à payer à cause des flottants.
        ScolariteCalcul.Solde s = ScolariteCalcul.calculer(100000, 0, 33333.33 + 33333.33 + 33333.34);
        assertEquals(0.0, s.resteAPayer());
        assertEquals(ScolariteCalcul.PAYE, s.statut());
    }
}