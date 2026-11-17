"""Curated synthetic fixtures, not player data or measured gameplay output."""

import hashlib
import json

# entity | authored richer memory | EN paraphrase | ES paraphrase | PT-BR paraphrase
SCENARIOS = """Seraphine|Seraphine is the village healer. She cures poison with silverleaf, but cannot revive the dead.|Who treats venom using a medicinal leaf?|¿Quién cura el envenenamiento con una hoja medicinal?|Quem trata envenenamento usando uma folha medicinal?
Vael|Commander Vael promised safe passage through the northern gate after we return his stolen seal.|Who offered protection at the entrance in exchange for a recovered emblem?|¿Quién ofreció paso seguro a cambio de recuperar su sello?|Quem prometeu passagem segura em troca de recuperar seu selo?
Mira|Mira the ferryman refuses coins and accepts only fresh bread as payment for crossing the river.|Who will take us across the water if we bring food instead of money?|¿Quién nos cruza el río a cambio de pan y no monedas?|Quem atravessa o rio em troca de pão em vez de moedas?
Orin|Orin keeps the archive key inside his left boot, not under the desk.|Who hides access to the records in his footwear?|¿Quién guarda la llave del archivo dentro de su bota?|Quem esconde a chave do arquivo dentro da bota?
Liora|Liora warned that the bell tower collapses at midnight and told us to avoid it.|Who warned about a building falling when the clock strikes twelve?|¿Quién advirtió que la torre se derrumba a medianoche?|Quem avisou que a torre desaba à meia-noite?
Tarek|Tarek the smith repairs iron weapons for free if we bring charcoal from the abandoned mine.|Who fixes damaged blades in exchange for fuel from the old pit?|¿Quién repara armas a cambio de carbón de la mina abandonada?|Quem conserta armas em troca de carvão da mina abandonada?
Nadia|Nadia saw blue lights in the forest yesterday but did not see any wolves.|Who reported a strange glow among the trees without spotting animals?|¿Quién vio luces azules en el bosque pero ningún lobo?|Quem viu luzes azuis na floresta mas nenhum lobo?
Eren|Eren cannot read the ancient inscription. He suggested asking the librarian instead.|Who admitted being unable to decipher old writing and referred us elsewhere?|¿Quién no pudo leer la inscripción y recomendó consultar a la bibliotecaria?|Quem não conseguiu ler a inscrição e recomendou consultar a bibliotecária?
Yuna|Yuna lends her lantern only during daylight and demands its return before sunset.|Who lets us borrow a light provided it comes back before nightfall?|¿Quién presta su farol con la condición de devolverlo antes del anochecer?|Quem empresta a lanterna desde que seja devolvida antes de escurecer?
Borin|Borin is allergic to honey. We promised never to add it to his tea.|Who must avoid a sweet ingredient because it makes him ill?|¿A quién le hace daño la miel y prometimos no ponerla en su té?|Quem tem alergia a mel e pediu para não colocá-lo no chá?
Asha|Asha the scout found a dry tunnel behind the waterfall that bypasses the flooded road.|Who discovered an underground detour around the submerged route?|¿Quién descubrió un túnel seco detrás de la cascada para evitar el camino inundado?|Quem descobriu um túnel seco atrás da cachoeira para evitar a estrada alagada?
Kenzo|Kenzo traded his map for our compass. The map marks a hidden orchard east of the ruins.|Who exchanged directions to a secret fruit garden for a navigation instrument?|¿Quién cambió un mapa de un huerto oculto por nuestra brújula?|Quem trocou um mapa de um pomar escondido pela nossa bússola?
Faye|Faye said the sleeping giant wakes only when someone plays a flute near the bridge.|Who knows which musical instrument awakens the enormous sleeper?|¿Quién sabe qué instrumento despierta al gigante dormido?|Quem sabe qual instrumento acorda o gigante adormecido?
Doran|Doran lost his memory after drinking from the black spring. Clean water did not restore it.|Who forgot his past after consuming water from a dark source?|¿Quién perdió sus recuerdos después de beber del manantial negro?|Quem perdeu as lembranças depois de beber da nascente negra?
Suki|Suki guards the west door and recognizes visitors by a three-note whistle.|Who checks identity using a short whistled tune at the western entrance?|¿Quién reconoce visitantes por un silbido de tres notas en la puerta oeste?|Quem reconhece visitantes por um assobio de três notas na porta oeste?
Ilan|Ilan owes us seven copper coins for delivering medicine to his daughter.|Who has an unpaid debt for bringing a remedy to a family member?|¿Quién nos debe siete monedas por entregar medicina a su hija?|Quem nos deve sete moedas por entregar remédio à filha?
Rhea|Rhea revealed that the dragon fears mirrors rather than swords.|Who told us that a reflection frightens the great reptile more than a blade?|¿Quién reveló que el dragón teme los espejos más que las espadas?|Quem revelou que o dragão teme espelhos mais do que espadas?
Nori|Nori gave us a red ribbon to identify friendly messengers during the festival.|Who provided a colored strip of cloth as a sign for allied couriers?|¿Quién nos dio una cinta roja para reconocer mensajeros aliados?|Quem nos deu uma fita vermelha para reconhecer mensageiros aliados?
Malik|Malik agreed to free the prisoner if we prove the tax collector forged the ledger.|Who will release the captive after evidence of falsified accounts?|¿Quién liberará al prisionero si probamos que el recaudador falsificó el libro?|Quem libertará o prisioneiro se provarmos que o cobrador falsificou o livro?
Anya|Anya plants moonflowers that bloom only in darkness and close when exposed to fire.|Who cultivates blossoms that open without light but shut near flames?|¿Quién cultiva flores que se abren en la oscuridad y se cierran junto al fuego?|Quem cultiva flores que abrem no escuro e fecham perto do fogo?
Haru|Haru warned us not to touch the golden idol because its surface spreads a sleeping curse.|Who said contact with a gilded statue causes enchanted slumber?|¿Quién advirtió que tocar el ídolo dorado provoca un sueño maldito?|Quem avisou que tocar o ídolo dourado provoca um sono amaldiçoado?
Elia|Elia carries the antidote in a green vial and the poison in a purple vial.|Who distinguishes the remedy from the toxin by bottle color?|¿Quién lleva el antídoto en un frasco verde y el veneno en uno morado?|Quem carrega o antídoto num frasco verde e o veneno num roxo?
Ronan|Ronan destroyed the rope bridge after the last refugee crossed it.|Who removed the river crossing once everyone escaping had passed?|¿Quién destruyó el puente de cuerda después de cruzar el último refugiado?|Quem destruiu a ponte de corda depois da passagem do último refugiado?
Mei|Mei asked us to deliver a sealed letter to the baker without opening it.|Who entrusted a private message for the person making bread?|¿Quién nos pidió entregar una carta cerrada al panadero sin abrirla?|Quem pediu para entregar uma carta lacrada ao padeiro sem abri-la?
Zara|Zara knows the librarian's secret name, Ashwing, which opens the stone vault.|Who knows the hidden name required to unlock the rocky treasury?|¿Quién conoce el nombre secreto de la bibliotecaria que abre la bóveda?|Quem conhece o nome secreto da bibliotecária que abre o cofre de pedra?"""

NEGATIVES = [
    (
        "Who owns the invisible airship?",
        "¿Quién posee el dirigible invisible?",
        "Quem é dono do dirigível invisível?",
    ),
    (
        "What is the password to the underwater palace?",
        "¿Cuál es la contraseña del palacio submarino?",
        "Qual é a senha do palácio submarino?",
    ),
    (
        "Who is the unnamed witch?",
        "¿Quién es la bruja sin nombre?",
        "Quem é a bruxa sem nome?",
    ),
    (
        "Where did we bury the emerald crown?",
        "¿Dónde enterramos la corona de esmeralda?",
        "Onde enterramos a coroa de esmeralda?",
    ),
    (
        "How many children does Seraphine have?",
        "¿Cuántos hijos tiene Seraphine?",
        "Quantos filhos Seraphine tem?",
    ),
    (
        "What is the librarian birth date?",
        "¿Cuál es la fecha de nacimiento de la bibliotecaria?",
        "Qual é a data de nascimento da bibliotecária?",
    ),
    (
        "Who stole our flying horse?",
        "¿Quién robó nuestro caballo volador?",
        "Quem roubou nosso cavalo voador?",
    ),
    (
        "Where is the queen imprisoned?",
        "¿Dónde está encarcelada la reina?",
        "Onde a rainha está presa?",
    ),
    (
        "Which god created the world?",
        "¿Qué dios creó el mundo?",
        "Qual deus criou o mundo?",
    ),
    (
        "What are the rules for resurrection?",
        "¿Cuáles son las reglas de resurrección?",
        "Quais são as regras de ressurreição?",
    ),
]


def build(size=1000, content_mode="rich"):
    if size < 25:
        raise ValueError("At least 25 campaign facts required")
    facts, queries = [], []
    exact = [
        "What do we know about {}?",
        "¿Qué sabemos sobre {}?",
        "O que sabemos sobre {}?",
    ]
    for i, line in enumerate(SCENARIOS.splitlines()):
        entity, content, *paraphrases = line.split("|")
        scene = "Vault Antechamber" if i % 2 else "Iron Keep"
        minimal = f"Spoke with {entity} in {scene}."
        facts.append(
            dict(
                id=i + 1,
                campaign="main",
                text=content if content_mode == "rich" else minimal,
                entity=entity,
                scene=scene,
                tags=["npc", "dialogue"],
                importance=0.7,
            )
        )
        # Same text/identity in another campaign must never enter candidate top-k.
        facts.append(dict(facts[-1], id=size + i + 1, campaign="foreign"))
        split = "calibration" if i < 8 else "evaluation"
        for lang, direct, para in zip(["en", "es", "pt-BR"], exact, paraphrases):
            for kind, text in [("exact", direct.format(entity)), ("paraphrase", para)]:
                queries.append(
                    dict(
                        id=f"{i}-{lang}-{kind}",
                        text=text,
                        language=lang,
                        kind=kind,
                        split=split,
                        relevant=[i + 1],
                        campaign="main",
                        scene=scene,
                        entity=entity if kind == "exact" else "",
                    )
                )
    for i in range(25, size):
        entity = f"Citizen{i:05d}"
        text = (
            f"{entity} maintains a numbered clay tile {i} in the municipal catalogue."
        )
        facts.append(
            dict(
                id=i + 1,
                campaign="main",
                text=text,
                entity=entity,
                scene="Vault Antechamber",
                tags=["npc", "dialogue"],
                importance=0.7,
            )
        )
    for i, group in enumerate(NEGATIVES):
        for lang, text in zip(["en", "es", "pt-BR"], group):
            queries.append(
                dict(
                    id=f"negative-{i}-{lang}",
                    text=text,
                    language=lang,
                    kind="unanswerable",
                    split="calibration" if i < 4 else "evaluation",
                    relevant=[],
                    campaign="main",
                    scene="Vault Antechamber",
                    entity="",
                )
            )
    return facts, queries


def fingerprint(facts, queries):
    return hashlib.sha256(
        json.dumps([facts, queries], sort_keys=True, ensure_ascii=False).encode()
    ).hexdigest()
