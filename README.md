# Hadaria HUD (Fabric 1.19.4)

4 HUD déplaçables : session farm (rubis / argent / exp par heure, monstres, cultures), métier (niveau, barre, exp restante, temps estimé),
classement factions (écart avec la faction au-dessus et en dessous) et classement individuel des farmeurs.

## Compiler sans rien installer (GitHub Actions)
1. Crée un dépôt GitHub vide et envoie-y tout le contenu de ce dossier (garde `.github/workflows/build.yml`).
2. Onglet **Actions** > run **build** > en bas, télécharge l'artefact **hadhud-jar**.
3. Dézippe : le `.jar` est le mod. Il demande **Fabric API 0.87.2+1.19.4**.

## Touches (modifiables dans Options > Contrôles > Hadaria HUD)
| Touche | Action |
|---|---|
| K | éditeur : glisser les HUD, molette = taille, clic droit = masquer/afficher |
| U | remettre la session à zéro |
| J | envoie `/topfarm` (met à jour le HUD factions) |
| N | envoie `/jobs`, lit le profil, referme le menu (met à jour le HUD métier) |
| M | change la période du HUD farmeurs (semaine / jour / mois) |
| G | mode debug : affiche dans le chat les messages d'actionbar reçus (pour diagnostiquer) |

Le HUD farmeurs se met à jour dès que tu ouvres le menu « Classement des farmeurs ».

## Config : `.minecraft/config/hadhud.json`
- `farmersCommand` : commande qui ouvre « Classement des farmeurs » (la touche N l'enverra après `/jobs`).
- `killRegex` / `cropRegex` : regex d'un message (actionbar ou chat) pour compter monstres / cultures. Vide = comptage côté client.
- `repeatWindowMs` : un gain identique au précédent reçu dans cet intervalle est ignoré (le serveur renvoie l'actionbar en boucle).
- `topCount`, `idleSeconds` (pause du chrono sans gain), positions et tailles des HUD.
