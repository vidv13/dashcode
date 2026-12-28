"""Adds the Wear OS screenshots to every Play store listing that has none, then prints the Wear OS release status."""

import pathlib
import sys

from google.oauth2 import service_account
from googleapiclient.discovery import build
from googleapiclient.errors import HttpError
from googleapiclient.http import MediaFileUpload

PACKAGE = "com.vernonit.dashcode"
IMAGE_TYPE = "wearScreenshots"


def attempt(label, request):
    try:
        request.execute()
        print(f"{label}: ok")
        return True
    except HttpError as error:
        print(f"{label}: refused, {error.resp.status} {error.reason}")
        return False


def commit(edits, edit, email):
    # The repository is public, so its logs must not show the full address
    name, _, domain = email.partition("@")
    print(f"Running as {name[:4]}***{name[-2:]}@{domain[:4]}***")

    attempt("validate", edits.validate(**edit))
    if attempt("commit", edits.commit(**edit)):
        return
    # Saves the change in Play Console without sending it for review
    if attempt("commit without review", edits.commit(**edit, changesNotSentForReview=True)):
        print("Send the change for review from Publishing overview in Play Console")
        return
    sys.exit("Play refused the change. Does this service account have 'Manage store presence'?")


def main(credentials_path, image_dir):
    images = sorted(pathlib.Path(image_dir).glob("*.png"))
    if not images:
        sys.exit(f"No screenshots in {image_dir}")

    credentials = service_account.Credentials.from_service_account_file(
        credentials_path, scopes=["https://www.googleapis.com/auth/androidpublisher"]
    )
    edits = build("androidpublisher", "v3", credentials=credentials).edits()
    edit = {"packageName": PACKAGE, "editId": edits.insert(packageName=PACKAGE, body={}).execute()["id"]}

    listings = edits.listings().list(**edit).execute().get("listings", [])
    if not listings:
        sys.exit("The app has no store listing yet")

    changed = False
    for listing in listings:
        target = {**edit, "language": listing["language"], "imageType": IMAGE_TYPE}
        existing = edits.images().list(**target).execute().get("images", [])
        if existing:
            print(f"{listing['language']}: already has {len(existing)} Wear OS screenshots, left unchanged")
        else:
            for image in images:
                media = MediaFileUpload(str(image), mimetype="image/png")
                edits.images().upload(**target, media_body=media).execute()
            changed = True
            print(f"{listing['language']}: uploaded {len(images)} Wear OS screenshots")
        text = listing.get("shortDescription", "") + listing.get("fullDescription", "")
        print(f"{listing['language']}: description mentions Wear OS: {'wear os' in text.lower()}")

    for track in edits.tracks().list(**edit).execute().get("tracks", []):
        for release in track.get("releases", []):
            print(f"track {track['track']}: {release.get('status')} {release.get('versionCodes', [])}")

    if changed:
        commit(edits, edit, credentials.service_account_email)
        print("Committed to Play")
    else:
        attempt("validate with no changes", edits.validate(**edit))
        edits.delete(**edit).execute()
        print("Nothing to upload")


if __name__ == "__main__":
    main(*sys.argv[1:])
